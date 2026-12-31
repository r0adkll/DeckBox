package app.deckbox.db.user

import app.cash.sqldelight.ExecutableQuery
import app.cash.sqldelight.db.QueryResult
import app.deckbox.core.logging.LogPriority
import app.deckbox.core.logging.bark

/**
 * Runs the query and leaves out, and logs, every row that does not decode, such as one of a game that only a newer
 * version of the app knows. The row stays in the database for that version.
 *
 * Use it instead of `executeAsList`, which throws for such a row, wherever a query can return rows of any game.
 */
fun <T : Any> ExecutableQuery<T>.decodeAsList(): List<T> = execute { cursor ->
  val rows = mutableListOf<T>()
  while (cursor.next().value) {
    try {
      rows += mapper(cursor)
    } catch (e: IllegalArgumentException) { // What the adapters throw. SerializationException is one
      bark("UserDatabase", LogPriority.WARN, throwable = e) { "Skipped row '${cursor.getString(0)}' of $this" }
    }
  }
  QueryResult.Value(rows)
}.value

/** The row of a query by id, or null if there is none or it does not decode. See [decodeAsList]. */
fun <T : Any> ExecutableQuery<T>.decodeAsOneOrNull(): T? = decodeAsList().singleOrNull()
