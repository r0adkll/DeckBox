package app.deckbox.common.test.db

import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.db.SqlSchema

/**
 * Creates an in-memory [SqlDriver] for the current platform with [schema] already created.
 *
 * @param name must differ between databases that are open at the same time.
 * @param foreignKeys whether SQLite enforces foreign keys.
 */
expect fun createTestDriver(
  schema: SqlSchema<QueryResult.Value<Unit>>,
  name: String,
  foreignKeys: Boolean = true,
): SqlDriver
