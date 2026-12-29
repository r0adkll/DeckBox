package app.deckbox.common.test.db

import app.cash.sqldelight.db.SqlDriver
import app.deckbox.DeckBoxDatabase
import app.deckbox.db.DatabaseFactory
import kotlinx.coroutines.test.TestResult
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest

/**
 * Creates an in-memory [SqlDriver] for the current platform with the [DeckBoxDatabase] schema
 * already created.
 */
expect fun createTestDriver(): SqlDriver

/**
 * Runs [block] in [runTest] against a fresh in-memory [DeckBoxDatabase]. The database is built with
 * the production [DatabaseFactory], so it uses the same column adapters as the app, and is closed
 * when [block] returns.
 */
fun testDb(block: suspend TestScope.(DeckBoxDatabase) -> Unit): TestResult = runTest {
  val driver = createTestDriver()
  try {
    block(DatabaseFactory(driver).build())
  } finally {
    driver.close()
  }
}
