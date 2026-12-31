package app.deckbox.db.user

import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Instant
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/**
 * New decks or booster packs, by id, that are not stored until the user changes something. They are lost when the app
 * ends. [T] is the row that will be stored.
 */
class Drafts<T : Any> {
  private val rows = MutableStateFlow<Map<String, T>>(emptyMap())

  /**
   * What [observeStored] emits, given the draft [id] or null if there is none.
   *
   * A draft disappears only after its row is stored, and [observeStored] starts again then. So if it takes the row
   * before the draft, there is no moment with neither.
   */
  @OptIn(ExperimentalCoroutinesApi::class)
  fun <R> observe(id: String, observeStored: (draft: T?) -> Flow<R>): Flow<R> = rows.map { it[id] }
    .distinctUntilChanged()
    .flatMapLatest(observeStored)
    .distinctUntilChanged()

  operator fun get(id: String): T? = rows.value[id]

  fun add(id: String, row: T) = rows.update { it + (id to row) }

  fun remove(id: String) = rows.update { it - id }

  /** For "Delete my data" (design 0007, section 8). A write that is still queued then finds no draft. */
  fun clear() = rows.update { emptyMap() }

  /**
   * Stores the draft with [insert] and returns it, or returns null if there is none. Call it in a
   * [UserDatabaseWriter.write]. The draft is dropped when that transaction commits.
   */
  fun store(database: UserDatabase, id: String, insert: (T) -> Unit): T? {
    val row = rows.value[id] ?: return null
    database.transaction {
      afterCommit { remove(id) }
      insert(row)
    }
    return row
  }
}

/**
 * When each of [size] cards that are added now was created: after [existing], and each later than the one before. Cards
 * are listed by it, and their ids cannot order them, because a card that is added again keeps its id.
 */
fun creationTimes(size: Int, now: Instant, existing: List<Instant>): List<Instant> {
  val first = existing.maxOrNull()?.let(now::after) ?: now
  return List(size) { first + it.milliseconds }
}

/** This time, or just after [previous] if the clock has not moved on since, so that two changes never share a time. */
fun Instant.after(previous: Instant): Instant = maxOf(this, previous + 1.milliseconds)
