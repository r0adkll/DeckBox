package app.deckbox.features.boosterpacks.impl.user

import app.deckbox.core.cards.Card
import app.deckbox.core.cards.CardKey
import app.deckbox.core.cards.Stacked
import app.deckbox.core.cards.stack
import app.deckbox.core.decks.BoosterPack
import app.deckbox.core.di.UserScope
import app.deckbox.core.games.Game
import app.deckbox.core.pricing.PriceRefresh
import app.deckbox.core.pricing.Valuation
import app.deckbox.core.time.FatherTime
import app.deckbox.core.time.nowInstant
import app.deckbox.db.user.Booster_pack_cards
import app.deckbox.db.user.Booster_packs
import app.deckbox.db.user.Drafts
import app.deckbox.db.user.UserDatabase
import app.deckbox.db.user.UserDatabaseReader
import app.deckbox.db.user.UserDatabaseWriter
import app.deckbox.db.user.after
import app.deckbox.db.user.creationTimes
import app.deckbox.db.user.decodeAsList
import app.deckbox.db.user.decodeAsOneOrNull
import app.deckbox.db.user.ensureSnapshot
import app.deckbox.db.user.snapshotsOf
import app.deckbox.db.user.toCard
import app.deckbox.features.boosterpacks.api.user.BoosterPackSummary
import app.deckbox.features.boosterpacks.api.user.UserBoosterPackRepository
import app.deckbox.features.cards.api.catalog.CatalogCardRepository
import app.deckbox.features.cards.api.catalog.observePriceRefresh
import app.deckbox.features.cards.api.catalog.observeValue
import app.deckbox.features.cards.api.catalog.refreshPrices
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlin.time.Instant
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid
import kotlinx.coroutines.flow.Flow

@SingleIn(UserScope::class)
@ContributesBinding(UserScope::class)
@Inject
class DatabaseUserBoosterPackRepository(
  private val reader: UserDatabaseReader,
  private val writer: UserDatabaseWriter,
  private val catalog: CatalogCardRepository,
  private val fatherTime: FatherTime,
) : UserBoosterPackRepository {

  private val drafts = Drafts<Booster_packs>()

  override fun observeBoosterPacks(): Flow<List<BoosterPackSummary>> = reader.observe(
    queries = { listOf(boosterPackQueries.selectAll(), boosterPackCardQueries.selectCovers()) },
    read = {
      boosterPackQueries.selectAll().decodeAsList() to boosterPackCardQueries.selectCovers().executeAsList()
    },
    transform = { (packs, covers) ->
      val byPack = covers.groupBy { it.booster_pack_id }
      packs.map { pack ->
        val cards = byPack[pack.id].orEmpty()
        BoosterPackSummary(
          boosterPack = pack.toDomain(),
          cardCount = cards.sumOf { it.count },
          images = cards.mapNotNull { it.image_small }.distinct(),
        )
      }
    },
  )

  override fun observeBoosterPack(id: String): Flow<BoosterPack?> = drafts.observe(id) { draft ->
    reader.observe(
      queries = { listOf(boosterPackQueries.selectById(id)) },
      read = { boosterPackQueries.selectById(id).decodeAsOneOrNull() },
      transform = { (it ?: draft)?.toDomain() },
    )
  }

  override fun observeCards(id: String): Flow<List<Stacked<Card>>> = reader.observe(
    queries = {
      listOf(boosterPackCardQueries.selectByBoosterPack(id), userCardQueries.selectByKeys(emptyList()))
    },
    read = {
      val cards = boosterPackCardQueries.selectByBoosterPack(id).decodeAsList()
      cards to snapshotsOf(cards.map { it.card_key })
    },
    transform = { (cards, snapshots) ->
      cards.map { snapshots.getValue(it.card_key).toCard().stack(it.count) }
    },
  )

  override fun observeValue(id: String): Flow<Valuation> =
    catalog.observeValue(observeCards(id), now = fatherTime::nowInstant)

  override fun observePriceRefresh(id: String): Flow<PriceRefresh> = catalog.observePriceRefresh(observeCards(id))

  override suspend fun refreshPrices(id: String): Result<Unit> = catalog.refreshPrices(observeCards(id))

  override fun createDraft(game: Game): String {
    val id = newId()
    val now = fatherTime.nowInstant()
    drafts.add(id, Booster_packs(id, game, name = null, created_at = now, updated_at = now, deleted_at = null))
    return id
  }

  override fun clearDrafts() = drafts.clear()

  override suspend fun rename(id: String, name: String): Boolean = writer.write {
    val pack = storedOrDraft(id) ?: return@write false
    if (pack.name == name) return@write false
    changePack(pack) { now -> boosterPackQueries.upsert(pack.copy(name = name, updated_at = now)) }
  }

  override suspend fun addCards(id: String, cards: List<Stacked<Card>>): Boolean = writer.write {
    val pack = storedOrDraft(id) ?: return@write false
    if (cards.isEmpty()) return@write false
    changePack(pack) { now ->
      cards.forEach { (card, count) ->
        require(card.game == pack.game) { "${card.key.value} cannot be added to a ${pack.game} pack" }
        require(count > 0) { "Cannot add $count copies of ${card.key.value}" }
        ensureSnapshot(card, now)
      }
      addRows(id, cards.map { (card, count) -> card.key to count }, now)
    }
  }

  override suspend fun removeCopies(id: String, card: CardKey, count: Int): Boolean = writer.write {
    require(count > 0) { "Cannot remove $count copies" }
    val pack = storedOrDraft(id) ?: return@write false
    val held = boosterPackCardQueries.selectByBoosterPack(id).executeAsList().find { it.card_key == card }
      ?: return@write false
    changePack(pack) { now ->
      if (held.count > count) {
        boosterPackCardQueries.upsert(held.copy(count = held.count - count, updated_at = now))
      } else {
        boosterPackCardQueries.softDelete(now = now, booster_pack_id = id, card_key = card)
      }
    }
  }

  override suspend fun duplicate(id: String): String? = writer.write {
    val pack = boosterPackQueries.selectById(id).decodeAsOneOrNull() ?: return@write null
    val now = fatherTime.nowInstant()
    val copy = pack.copy(id = newId(), created_at = now, updated_at = now)
    boosterPackQueries.upsert(copy)
    val cards = boosterPackCardQueries.selectByBoosterPack(id).executeAsList()
    addRows(copy.id, cards.map { it.card_key to it.count }, now)
    copy.id
  }

  override suspend fun delete(id: String) = writer.write {
    boosterPackQueries.softDelete(now = fatherTime.nowInstant(), id = id)
    drafts.remove(id)
  }

  private fun UserDatabase.storedOrDraft(id: String): Booster_packs? =
    boosterPackQueries.selectById(id).decodeAsOneOrNull() ?: drafts[id]

  /**
   * Runs [block], storing [pack] first if it is a draft. Call it only if there is something to change. Returns false if
   * the draft was cleared meanwhile.
   */
  private fun UserDatabase.changePack(pack: Booster_packs, block: UserDatabase.(Instant) -> Unit): Boolean {
    if (boosterPackQueries.selectById(pack.id).executeAsOneOrNull() == null) {
      drafts.store(this, pack.id) { boosterPackQueries.upsert(it) } ?: return false
    }
    val now = fatherTime.nowInstant().after(pack.updated_at)
    block(now)
    boosterPackQueries.touch(now = now, id = pack.id)
    return true
  }

  private fun UserDatabase.addRows(packId: String, cards: List<Pair<CardKey, Int>>, now: Instant) {
    val existing = boosterPackCardQueries.selectByBoosterPack(packId).executeAsList().map { it.created_at }
    cards.zip(creationTimes(cards.size, now, existing)).forEach { (added, createdAt) ->
      val (card, count) = added
      boosterPackCardQueries.add(
        Booster_pack_cards(
          id = newId(),
          booster_pack_id = packId,
          card_key = card,
          count = count,
          created_at = createdAt,
          updated_at = now,
          deleted_at = null,
        ),
      )
    }
  }
}

private fun Booster_packs.toDomain() = BoosterPack(
  id = id,
  game = game,
  name = name,
  createdAt = created_at,
  updatedAt = updated_at,
)

@OptIn(ExperimentalUuidApi::class)
private fun newId(): String = Uuid.random().toString()
