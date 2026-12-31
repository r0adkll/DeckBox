package app.deckbox.db.catalog

import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.db.SqlSchema

/**
 * The version of what the catalog database holds, and part of its file name. Design 0001, sections 2.3 and 5.1.
 *
 * The catalog has no migrations. Raise this for any change to its schema, for a change to a stored class that old rows
 * cannot be decoded into, and when the app starts using an upstream field that stored rows lack. The next start then
 * opens a new, empty file and deletes the old one.
 */
const val CATALOG_CONTENT_VERSION = 1

/** The platform's database directory. Names are plain file names, without a path. */
interface CatalogFiles {
  /** Every file in the directory, including the journals SQLite keeps beside a database. */
  fun names(): List<String>

  /**
   * Deletes the database called [name] and its journals. Does nothing if there is none.
   *
   * @throws Exception if the database is still there afterwards
   */
  fun delete(name: String)

  /** Opens the database called [name] with foreign keys on, creating it with [schema] if it does not exist. */
  fun open(name: String, schema: SqlSchema<QueryResult.Value<Unit>>): SqlDriver
}

internal fun catalogFileName(version: Int): String = "catalog-v$version.db"

/** The catalog databases of other versions among these file names, also when only a journal of one is left. */
internal fun List<String>.otherCatalogs(current: String): Set<String> =
  mapNotNull { CATALOG_FILE.matchEntire(it)?.groupValues?.get(1) }.toSet() - current

private val CATALOG_FILE = Regex("""(catalog-v\d+\.db)(?:-wal|-shm|-journal)?""")
