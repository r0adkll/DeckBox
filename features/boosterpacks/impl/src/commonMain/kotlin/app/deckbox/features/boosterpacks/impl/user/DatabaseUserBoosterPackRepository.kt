package app.deckbox.features.boosterpacks.impl.user

import app.deckbox.core.cards.Card
import app.deckbox.core.cards.CardKey
import app.deckbox.core.decks.BoosterPack
import app.deckbox.core.di.UserScope
import app.deckbox.core.games.Game
import app.deckbox.core.model.Stacked
import app.deckbox.core.model.stack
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
import app.deckbox.db.user.ensureSnapshot
import app.deckbox.db.user.snapshotsOf
import app.deckbox.db.user.toCard
import app.deckbox.features.boosterpacks.api.user.BoosterPackSummary
import app.deckbox.features.boosterpacks.api.user.UserBoosterPackRepository
import app.deckbox.features.cards.api.catalog.CatalogCardRepository
import app.deckbox.features.cards.api.catalog.observeValue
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
      boosterPackQueries.selectAll().executeAsList() to boosterPackCardQueries.selectCovers().executeAsList()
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
      read = { boosterPackQueries.selectById(id).executeAsOneOrNull() },
      transform = { (it ?: draft)?.toDomain() },
    )
  }

  override fun observeCards(id: String): Flow<List<Stacked<Card>>> = reader.observe(
    queries = {
      listOf(boosterPackCardQueries.selectByBoosterPack(id), userCardQueries.selectByKeys(emptyList()))
    },
    read = {
      val cards = boosterPackCardQueries.selectByBoosterPack(id).executeAsList()
      cards to snapshotsOf(cards.map { it.card_key })
    },
    transform = { (cards, snapshots) ->
      cards.map { snapshots.getValue(it.card_key).toCard().stack(it.count) }
    },
  )

  override fun observeValue(id: String): Flow<Valuation> =
    catalog.observeValue(observeCards(id), now = fatherTime::nowInstant)

  override fun createDraft(game: Game): String {
    val id = newId()
    val now = fatherTime.nowInstant()
    drafts.add(id, Booster_packs(id, game, name = null, created_at = now, updated_at = now, deleted_at = null))
    return id
  }

  override fun clearDrafts() = drafts.clear()

  override suspend fun rename(id: String, name: String): Boolean = writer.write {
    changePack(id) { pack, now -> boosterPackQueries.upsert(pack.copy(name = name, updated_at = now)) }
  }

  override suspend fun addCards(id: String, cards: List<Stacked<Card>>): Boolean = writer.write {
    changePack(id) { pack, now ->
      cards.forEach { (card, count) ->
        require(card.game == pack.game) { "${card.key.value} cannot be added to a ${pack.game} pack" }
        require(count > 0) { "Cannot add $count copies of ${card.key.value}" }
        ensureSnapshot(card, now)
        boosterPackCardQueries.add(newCard(pack.id, card.key, count, now))
      }
    }
  }

  override suspend fun removeCopies(id: String, card: CardKey, count: Int): Boolean = writer.write {
    require(count > 0) { "Cannot remove $count copies" }
    changePack(id) { pack, now ->
      val held = boosterPackCardQueries.selectByBoosterPack(pack.id).executeAsList().find { it.card_key == card }
      if (held != null && held.count > count) {
        boosterPackCardQueries.upsert(held.copy(count = held.count - count, updated_at = now))
      } else {
        boosterPackCardQueries.softDelete(now = now, booster_pack_id = pack.id, card_key = card)
      }
    }
  }

  override suspend fun duplicate(id: String): String? = writer.write {
    val pack = boosterPackQueries.selectById(id).executeAsOneOrNull() ?: return@write null
    val now = fatherTime.nowInstant()
    val copy = pack.copy(id = newId(), created_at = now, updated_at = now)
    boosterPackQueries.upsert(copy)
    boosterPackCardQueries.selectByBoosterPack(id).executeAsList().forEach {
      boosterPackCardQueries.add(newCard(copy.id, it.card_key, it.count, now))
    }
    copy.id
  }

  override suspend fun delete(id: String) = writer.write {
    boosterPackQueries.softDelete(now = fatherTime.nowInstant(), id = id)
    drafts.remove(id)
  }

  /** Runs [block] on the stored pack, storing it first if it is a draft. Returns false if it is neither. */
  private fun UserDatabase.changePack(id: String, block: UserDatabase.(Booster_packs, Instant) -> Unit): Boolean {
    val pack = boosterPackQueries.selectById(id).executeAsOneOrNull()
      ?: drafts.store(this, id) { boosterPackQueries.upsert(it) }
      ?: return false
    val now = fatherTime.nowInstant().after(pack.updated_at)
    block(pack, now)
    boosterPackQueries.touch(now = now, id = id)
    return true
  }
}

private fun Booster_packs.toDomain() = BoosterPack(
  id = id,
  game = game,
  name = name,
  createdAt = created_at,
  updatedAt = updated_at,
)

private fun newCard(packId: String, card: CardKey, count: Int, now: Instant) = Booster_pack_cards(
  id = newId(),
  booster_pack_id = packId,
  card_key = card,
  count = count,
  created_at = now,
  updated_at = now,
  deleted_at = null,
)

/** Version 7 ids sort by when they were made, which keeps the order of cards that are added together. */
@OptIn(ExperimentalUuidApi::class)
private fun newId(): String = Uuid.generateV7().toString()
