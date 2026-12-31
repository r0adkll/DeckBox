package app.deckbox.decks.impl.user

import app.deckbox.core.cards.Card
import app.deckbox.core.cards.CardKey
import app.deckbox.core.decks.Deck
import app.deckbox.core.decks.DeckContents
import app.deckbox.core.di.UserScope
import app.deckbox.core.games.Game
import app.deckbox.core.model.Stacked
import app.deckbox.core.model.stack
import app.deckbox.core.pricing.PriceRefresh
import app.deckbox.core.pricing.Valuation
import app.deckbox.core.time.FatherTime
import app.deckbox.core.time.nowInstant
import app.deckbox.db.user.Deck_cards
import app.deckbox.db.user.Decks
import app.deckbox.db.user.Drafts
import app.deckbox.db.user.UserDatabase
import app.deckbox.db.user.UserDatabaseReader
import app.deckbox.db.user.UserDatabaseWriter
import app.deckbox.db.user.User_cards
import app.deckbox.db.user.after
import app.deckbox.db.user.creationTimes
import app.deckbox.db.user.decodeAsList
import app.deckbox.db.user.decodeAsOneOrNull
import app.deckbox.db.user.ensureSnapshot
import app.deckbox.db.user.snapshotsOf
import app.deckbox.db.user.toCard
import app.deckbox.features.cards.api.catalog.CatalogCardRepository
import app.deckbox.features.cards.api.catalog.observePriceRefresh
import app.deckbox.features.cards.api.catalog.observeValue
import app.deckbox.features.cards.api.catalog.refreshPrices
import app.deckbox.features.decks.api.user.DeckSummary
import app.deckbox.features.decks.api.user.UserDeckRepository
import app.deckbox.games.api.Validation
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlin.time.Instant
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

@SingleIn(UserScope::class)
@ContributesBinding(UserScope::class)
@Inject
class DatabaseUserDeckRepository(
  private val reader: UserDatabaseReader,
  private val writer: UserDatabaseWriter,
  private val catalog: CatalogCardRepository,
  private val checks: DeckChecks,
  private val fatherTime: FatherTime,
) : UserDeckRepository {

  private val drafts = Drafts<Decks>()

  override fun observeDecks(): Flow<List<DeckSummary>> = reader.observe(
    queries = { listOf(deckQueries.selectAll(), deckCardQueries.selectCovers()) },
    read = { deckQueries.selectAll().decodeAsList() to deckCardQueries.selectCovers().executeAsList() },
    transform = { (decks, covers) ->
      val byDeck = covers.groupBy { it.deck_id }
      decks.map { deck ->
        val cards = byDeck[deck.id].orEmpty()
        DeckSummary(
          deck = deck.toDomain(),
          cardCount = cards.sumOf { it.count },
          images = cards.mapNotNull { it.image_small }.distinct(),
        )
      }
    },
  )

  override fun observeDeck(deckId: String): Flow<Deck?> = drafts.observe(deckId) { draft ->
    reader.observe(
      queries = { listOf(deckQueries.selectById(deckId)) },
      read = { deckQueries.selectById(deckId).decodeAsOneOrNull() },
      transform = { (it ?: draft)?.toDomain() },
    )
  }

  override fun observeContents(deckId: String): Flow<DeckContents?> = observeStored(deckId) { it?.contents() }

  override fun observeValidation(deckId: String): Flow<Validation?> =
    observeChecks(deckId) { setOf(it.format) }.map { it?.values?.single() }

  override fun observeValidations(deckId: String, formats: Set<String?>): Flow<Map<String?, Validation>?> =
    observeChecks(deckId) { formats }

  private fun observeChecks(deckId: String, formats: (Decks) -> Set<String?>): Flow<Map<String?, Validation>?> =
    observeStored(deckId) { stored ->
      if (stored == null) checks.forget(deckId)
      stored?.let { checks.check(deckId, it.version, formats(it.deck), it::contents) }
    }

  override fun observeValue(deckId: String): Flow<Valuation> = catalog.observeValue(
    cards = observeCards(deckId),
    now = fatherTime::nowInstant,
  )

  override fun observePriceRefresh(deckId: String): Flow<PriceRefresh> =
    catalog.observePriceRefresh(observeCards(deckId))

  override suspend fun refreshPrices(deckId: String): Result<Unit> = catalog.refreshPrices(observeCards(deckId))

  /** The cards of every board. */
  private fun observeCards(deckId: String): Flow<List<Stacked<Card>>> =
    observeContents(deckId).map { it?.cards?.values?.flatten().orEmpty() }.distinctUntilChanged()

  override fun createDraft(game: Game): String {
    val id = newId()
    val now = fatherTime.nowInstant()
    drafts.add(id, newDeck(id, game, name = null, now))
    return id
  }

  override fun clearDrafts() = drafts.clear()

  override suspend fun edit(deckId: String, change: (Deck) -> Deck): Boolean = writer.write {
    val deck = storedOrDraft(deckId) ?: return@write false
    val changed = change(deck.toDomain())
    val edited = deck.copy(
      name = changed.name,
      description = changed.description,
      tags = changed.tags,
      format = changed.format,
    )
    if (edited == deck) return@write false
    changeDeck(deck) { now -> deckQueries.upsert(edited.copy(updated_at = now)) }
  }

  override suspend fun addCards(deckId: String, cards: List<Stacked<Card>>, board: String): Boolean = writer.write {
    val deck = storedOrDraft(deckId) ?: return@write false
    if (cards.isEmpty()) return@write false
    changeDeck(deck) { now -> add(deck, cards, board, now) }
  }

  override suspend fun addBoosterPack(deckId: String, boosterPackId: String, board: String): Boolean = writer.write {
    val pack = boosterPackQueries.selectById(boosterPackId).decodeAsOneOrNull() ?: return@write false
    val deck = storedOrDraft(deckId) ?: return@write false
    require(pack.game == deck.game) { "A ${pack.game} pack cannot be added to a ${deck.game} deck" }
    // Their snapshots are there already
    val cards = boosterPackCardQueries.selectByBoosterPack(boosterPackId).executeAsList()
    if (cards.isEmpty()) return@write false
    changeDeck(deck) { now -> addRows(deckId, cards.map { NewCard(it.card_key, board, it.count) }, now) }
  }

  override suspend fun removeCopies(deckId: String, card: CardKey, count: Int, board: String): Boolean = writer.write {
    require(count > 0) { "Cannot remove $count copies" }
    remove(deckId, card, count, board)
  }

  override suspend fun removeCard(deckId: String, card: CardKey, board: String): Boolean = writer.write {
    remove(deckId, card, count = Int.MAX_VALUE, board)
  }

  override suspend fun import(game: Game, name: String, cards: List<Stacked<Card>>): String = writer.write {
    val now = fatherTime.nowInstant()
    val deck = newDeck(newId(), game, name, now)
    deckQueries.upsert(deck)
    add(deck, cards, UserDeckRepository.MAIN_BOARD, now)
    deck.id
  }

  override suspend fun duplicate(deckId: String): String? = writer.write {
    val deck = deckQueries.selectById(deckId).decodeAsOneOrNull() ?: return@write null
    val now = fatherTime.nowInstant()
    val copy = deck.copy(id = newId(), created_at = now, updated_at = now)
    deckQueries.upsert(copy)
    val cards = deckCardQueries.selectByDeck(deckId).executeAsList()
    addRows(copy.id, cards.map { NewCard(it.card_key, it.board, it.count) }, now)
    copy.id
  }

  override suspend fun delete(deckId: String) = writer.write {
    deckQueries.softDelete(now = fatherTime.nowInstant(), id = deckId)
    drafts.remove(deckId)
  }

  private fun UserDatabase.storedOrDraft(deckId: String): Decks? =
    deckQueries.selectById(deckId).decodeAsOneOrNull() ?: drafts[deckId]

  /**
   * Runs [block], storing [deck] first if it is a draft. Call it only if there is something to change. Returns false if
   * the draft was cleared meanwhile.
   *
   * The time is always later than the deck's last change, because results are kept by it. See [DeckChecks.Version].
   */
  private fun UserDatabase.changeDeck(deck: Decks, block: UserDatabase.(Instant) -> Unit): Boolean {
    if (deckQueries.selectById(deck.id).executeAsOneOrNull() == null) {
      drafts.store(this, deck.id) { deckQueries.upsert(it) } ?: return false
    }
    val now = fatherTime.nowInstant().after(deck.updated_at)
    block(now)
    deckQueries.touch(now = now, id = deck.id)
    return true
  }

  private fun UserDatabase.remove(deckId: String, card: CardKey, count: Int, board: String): Boolean {
    val deck = storedOrDraft(deckId) ?: return false
    val held = deckCardQueries.selectByDeck(deckId).executeAsList().find { it.card_key == card && it.board == board }
      ?: return false
    return changeDeck(deck) { now ->
      if (held.count > count) {
        deckCardQueries.upsert(held.copy(count = held.count - count, updated_at = now))
      } else {
        deckCardQueries.softDelete(now = now, deck_id = deckId, card_key = card, board = board)
      }
    }
  }

  private fun UserDatabase.add(deck: Decks, cards: List<Stacked<Card>>, board: String, now: Instant) {
    cards.forEach { (card, count) ->
      require(card.game == deck.game) { "${card.key.value} cannot be added to a ${deck.game} deck" }
      require(count > 0) { "Cannot add $count copies of ${card.key.value}" }
      ensureSnapshot(card, now)
    }
    addRows(deck.id, cards.map { (card, count) -> NewCard(card.key, board, count) }, now)
  }

  private fun UserDatabase.addRows(deckId: String, cards: List<NewCard>, now: Instant) {
    val existing = deckCardQueries.selectByDeck(deckId).executeAsList().map { it.created_at }
    cards.zip(creationTimes(cards.size, now, existing)).forEach { (card, createdAt) ->
      deckCardQueries.add(
        Deck_cards(
          id = newId(),
          deck_id = deckId,
          card_key = card.key,
          board = card.board,
          count = card.count,
          created_at = createdAt,
          updated_at = now,
          deleted_at = null,
        ),
      )
    }
  }

  private class NewCard(val key: CardKey, val board: String, val count: Int)

  /** A deck with its cards, read in one transaction. A draft has no cards. */
  private class StoredDeck(
    val deck: Decks,
    val cards: List<Deck_cards> = emptyList(),
    val snapshots: Map<CardKey, User_cards> = emptyMap(),
  ) {
    val version get() = DeckChecks.Version(deck.updated_at, snapshots.values.maxOfOrNull { it.refreshed_at })

    fun contents(): DeckContents {
      val byKey = snapshots.mapValues { (_, row) -> row.toCard() }
      return DeckContents(
        game = deck.game,
        format = deck.format,
        cards = cards.groupBy({ it.board }, { byKey.getValue(it.card_key).stack(it.count) }),
      )
    }
  }

  private fun <R> observeStored(deckId: String, transform: (StoredDeck?) -> R): Flow<R> =
    drafts.observe(deckId) { draft ->
      reader.observe(
        queries = {
          listOf(
            deckQueries.selectById(deckId),
            deckCardQueries.selectByDeck(deckId),
            userCardQueries.selectByKeys(emptyList()),
          )
        },
        read = {
          deckQueries.selectById(deckId).decodeAsOneOrNull()?.let { deck ->
            val cards = deckCardQueries.selectByDeck(deckId).executeAsList()
            StoredDeck(deck, cards, snapshotsOf(cards.map { it.card_key }))
          }
        },
        transform = { stored -> transform(stored ?: draft?.let { StoredDeck(it) }) },
      )
    }
}

private fun Decks.toDomain() = Deck(
  id = id,
  game = game,
  name = name,
  description = description,
  tags = tags,
  format = format,
  createdAt = created_at,
  updatedAt = updated_at,
)

private fun newDeck(id: String, game: Game, name: String?, now: Instant) = Decks(
  id = id,
  game = game,
  name = name,
  description = null,
  tags = emptySet(),
  format = null,
  created_at = now,
  updated_at = now,
  deleted_at = null,
)

@OptIn(ExperimentalUuidApi::class)
private fun newId(): String = Uuid.random().toString()
