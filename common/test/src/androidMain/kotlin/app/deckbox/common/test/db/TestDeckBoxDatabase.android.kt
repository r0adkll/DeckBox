package app.deckbox.common.test.db

import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import app.deckbox.DeckBoxDatabase

actual fun createTestDriver(): SqlDriver {
  return JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY).also {
    DeckBoxDatabase.Schema.create(it)
  }
}
