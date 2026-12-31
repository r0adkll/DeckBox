package app.deckbox.db.user

import app.deckbox.core.cards.CollectionEntry
import kotlin.time.Instant
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

/**
 * Adds [count] copies to the entry with this [identity], creating or reviving it. An identity with only a card and a
 * variant is a quick add. The card needs a snapshot first; see [ensureSnapshot]. Design 0001, section 5.3.
 */
@OptIn(ExperimentalUuidApi::class)
fun UserDatabase.addToCollection(identity: CollectionEntry.Identity, count: Int, now: Instant) {
  require(count > 0) { "Cannot add $count copies" }
  collectionEntryQueries.add(
    Collection_entries(
      id = Uuid.random().toString(),
      card_key = identity.cardKey,
      variant = identity.variant,
      condition = identity.condition,
      grade_company = identity.gradeCompany,
      grade = identity.grade,
      count = count,
      created_at = now,
      updated_at = now,
      deleted_at = null,
    ),
  )
}

/**
 * Moves [count] copies from the entry [entryId] to the entry of the same card and variant with this condition or
 * grade. An entry left with no copies is deleted. Design 0001, section 5.3.
 *
 * @return false, with nothing changed, if there is no such entry or it holds fewer than [count]
 */
fun UserDatabase.refineCollectionEntry(
  entryId: String,
  count: Int,
  now: Instant,
  condition: String? = null,
  gradeCompany: String? = null,
  grade: String? = null,
): Boolean = transactionWithResult {
  require(count > 0) { "Cannot move $count copies" }
  val entry = collectionEntryQueries.selectById(entryId).executeAsOneOrNull()
  if (entry == null || entry.count < count) return@transactionWithResult false

  val identity = CollectionEntry.Identity(entry.card_key, entry.variant, condition, gradeCompany, grade)
  collectionEntryQueries.subtract(amount = count, now = now, id = entryId)
  addToCollection(identity, count, now)
  true
}
