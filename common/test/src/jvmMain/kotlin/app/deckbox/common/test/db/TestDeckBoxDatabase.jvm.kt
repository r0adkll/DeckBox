package app.deckbox.common.test.db

import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import app.deckbox.DeckBoxDatabase
import java.util.Properties

actual fun createTestDriver(foreignKeys: Boolean): SqlDriver {
  val properties = Properties().apply { put("foreign_keys", foreignKeys.toString()) }
  return JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY, properties).also {
    DeckBoxDatabase.Schema.create(it)
  }
}
