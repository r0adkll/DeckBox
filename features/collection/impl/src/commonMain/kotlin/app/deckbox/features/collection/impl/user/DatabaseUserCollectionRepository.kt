package app.deckbox.features.collection.impl.user

import app.deckbox.core.cards.Card
import app.deckbox.core.cards.CardKey
import app.deckbox.core.cards.CollectionEntry
import app.deckbox.core.cards.ExpansionKey
import app.deckbox.core.di.UserScope
import app.deckbox.core.time.FatherTime
import app.deckbox.core.time.nowInstant
import app.deckbox.db.user.Collection_entries
import app.deckbox.db.user.UserDatabase
import app.deckbox.db.user.UserDatabaseReader
import app.deckbox.db.user.UserDatabaseWriter
import app.deckbox.db.user.addToCollection
import app.deckbox.db.user.decodeAsList
import app.deckbox.db.user.decodeAsOneOrNull
import app.deckbox.db.user.ensureSnapshot
import app.deckbox.db.user.refineCollectionEntry
import app.deckbox.db.user.toCard
import app.deckbox.features.collection.api.user.CollectedCount
import app.deckbox.features.collection.api.user.CollectedVariant
import app.deckbox.features.collection.api.user.UserCollectionRepository
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.flow.Flow

@SingleIn(UserScope::class)
@ContributesBinding(UserScope::class)
@Inject
class DatabaseUserCollectionRepository(
  private val reader: UserDatabaseReader,
  private val writer: UserDatabaseWriter,
  private val fatherTime: FatherTime,
) : UserCollectionRepository {

  override fun observeCard(card: CardKey): Flow<List<CollectedVariant>> = reader.observe(
    queries = { listOf(collectionEntryQueries.selectByCard(card), userCardQueries.selectByKey(card)) },
    read = {
      collectionEntryQueries.selectByCard(card).executeAsList() to
        userCardQueries.selectByKey(card).executeAsOneOrNull()
    },
    transform = { (entries, snapshot) ->
      if (entries.isEmpty()) emptyList() else entries.byVariant(checkNotNull(snapshot).toCard())
    },
  )

  override fun observeCounts(): Flow<Map<CardKey, Int>> = reader.observe(
    queries = { listOf(collectionEntryQueries.countsByCard()) },
    read = { collectionEntryQueries.countsByCard().decodeAsList() },
    transform = { rows -> rows.associate { it.card_key to it.count.toInt() } },
  )

  override fun observeExpansionCounts(): Flow<Map<ExpansionKey, CollectedCount>> = reader.observe(
    queries = { listOf(collectionEntryQueries.countsByExpansion()) },
    read = { collectionEntryQueries.countsByExpansion().decodeAsList() },
    transform = { rows ->
      rows.associate { it.expansion_key to CollectedCount(it.cards.toInt(), it.copies.toInt()) }
    },
  )

  override suspend fun quickAdd(card: Card, variant: String, count: Int) = writer.write {
    val now = fatherTime.nowInstant()
    ensureSnapshot(card, now)
    addToCollection(CollectionEntry.Identity(card.key, variant), count, now)
  }

  override suspend fun quickRemove(card: CardKey, variant: String, count: Int): Boolean = writer.write {
    val plain = CollectionEntry.Identity(card, variant)
    val entry = collectionEntryQueries.selectByCard(card).executeAsList().find { it.identity == plain }
    entry != null && subtract(entry, count)
  }

  override suspend fun remove(entryId: String, count: Int): Boolean = writer.write {
    val entry = collectionEntryQueries.selectById(entryId).decodeAsOneOrNull()
    entry != null && subtract(entry, count)
  }

  private fun UserDatabase.subtract(entry: Collection_entries, count: Int): Boolean {
    require(count > 0) { "Cannot remove $count copies" }
    if (entry.count < count) return false
    collectionEntryQueries.subtract(amount = count, now = fatherTime.nowInstant(), id = entry.id)
    return true
  }

  override suspend fun refineToCondition(entryId: String, count: Int, condition: String): Boolean = writer.write {
    refineCollectionEntry(entryId, count, fatherTime.nowInstant(), condition = condition)
  }

  override suspend fun refineToGrade(entryId: String, count: Int, company: String, grade: String): Boolean =
    writer.write {
      refineCollectionEntry(entryId, count, fatherTime.nowInstant(), gradeCompany = company, grade = grade)
    }
}

private fun List<Collection_entries>.byVariant(card: Card): List<CollectedVariant> {
  val order = card.variants.map { it.name }
  return groupBy { it.variant }
    .map { (name, entries) -> CollectedVariant(name, isRecognized = name in order, entries.map { it.toDomain() }) }
    .sortedWith(
      compareBy({ !it.isRecognized }, { if (it.isRecognized) order.indexOf(it.name) else 0 }, { it.name }),
    )
}

private fun Collection_entries.toDomain() = CollectionEntry(
  id = id,
  identity = identity,
  count = count,
  createdAt = created_at,
  updatedAt = updated_at,
)

private val Collection_entries.identity: CollectionEntry.Identity
  get() = CollectionEntry.Identity(card_key, variant, condition, grade_company, grade)
