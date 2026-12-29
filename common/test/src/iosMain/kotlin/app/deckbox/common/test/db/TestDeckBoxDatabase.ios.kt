package app.deckbox.common.test.db

import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.native.NativeSqliteDriver
import app.deckbox.DeckBoxDatabase

actual fun createTestDriver(): SqlDriver {
  return NativeSqliteDriver(
    schema = DeckBoxDatabase.Schema,
    name = "test.db",
    onConfiguration = { it.copy(inMemory = true) },
  )
}
