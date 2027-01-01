package app.deckbox.common.test.db

import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.db.SqlSchema
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import java.util.Properties

actual fun createTestDriver(
  schema: SqlSchema<QueryResult.Value<Unit>>,
  name: String,
  foreignKeys: Boolean,
): SqlDriver {
  val properties = Properties().apply { put("foreign_keys", foreignKeys.toString()) }
  return JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY, properties).also {
    schema.create(it)
  }
}
