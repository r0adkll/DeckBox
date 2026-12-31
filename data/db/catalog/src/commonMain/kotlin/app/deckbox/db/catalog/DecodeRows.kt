package app.deckbox.db.catalog

import app.cash.sqldelight.ExecutableQuery
import app.cash.sqldelight.db.QueryResult
import app.deckbox.core.logging.LogPriority
import app.deckbox.core.logging.bark

/**
 * Runs the query and leaves out, and logs, every row that does not decode, so that the caller refetches it. Design
 * 0001, section 2.3, rule 4. Use it instead of `executeAsList` and `executeAsOneOrNull`, which throw for such a row.
 *
 * @param onUndecodable receives the text of the row's first column, which for cards, variants and expansions is the key
 */
fun <T : Any> ExecutableQuery<T>.decodeAsList(onUndecodable: (firstColumn: String?) -> Unit = {}): List<T> =
  execute { cursor ->
    val rows = mutableListOf<T>()
    while (cursor.next().value) {
      try {
        rows += mapper(cursor)
      } catch (e: IllegalArgumentException) { // SerializationException is one
        val firstColumn = cursor.getString(0)
        bark("CatalogDatabase", LogPriority.WARN, throwable = e) { "Undecodable row '$firstColumn' in $this" }
        onUndecodable(firstColumn)
      }
    }
    QueryResult.Value(rows)
  }.value
