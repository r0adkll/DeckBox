package app.deckbox.common.test.db

import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.db.SqlSchema
import app.deckbox.DeckBoxDatabase
import app.deckbox.db.DatabaseFactory
import kotlinx.coroutines.test.TestResult
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest

/**
 * Creates an in-memory [SqlDriver] for the current platform with [schema] already created.
 *
 * @param name must differ between databases that are open at the same time.
 * @param foreignKeys whether SQLite enforces foreign keys, see [testDb].
 */
expect fun createTestDriver(
  schema: SqlSchema<QueryResult.Value<Unit>>,
  name: String,
  foreignKeys: Boolean = true,
): SqlDriver

/** The same with the [DeckBoxDatabase] schema. */
fun createTestDriver(foreignKeys: Boolean = true): SqlDriver =
  createTestDriver(DeckBoxDatabase.Schema, name = "test.db", foreignKeys = foreignKeys)

/**
 * Runs [block] in [runTest] against a fresh in-memory [DeckBoxDatabase]. The database is built with
 * the production [DatabaseFactory], so it uses the same column adapters as the app, and is closed
 * when [block] returns.
 *
 * @param foreignKeys whether SQLite enforces foreign keys, including `ON DELETE CASCADE`. The default
 * matches production Android. Production iOS and desktop currently run with enforcement off, so tests
 * of those platforms' behaviour pass `foreignKeys = false`.
 */
fun testDb(
  foreignKeys: Boolean = true,
  block: suspend TestScope.(DeckBoxDatabase) -> Unit,
): TestResult = runTest {
  val driver = createTestDriver(foreignKeys)
  try {
    block(DatabaseFactory(driver).build())
  } finally {
    driver.close()
  }
}
