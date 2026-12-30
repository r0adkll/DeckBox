package app.deckbox.db

import app.cash.sqldelight.TransacterImpl
import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.db.SqlSchema
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import java.io.File
import java.nio.file.Files
import java.util.Properties

/**
 * Opens the database at [databaseFile], creating the file, its directory and [schema] if they do not exist.
 *
 * The schema version is recorded in SQLite's `user_version`, as the Android and native drivers do, and marks a
 * database that already has its schema. An existing database is never dropped or rebuilt. There are no
 * migrations yet, so a file at another version is opened as it is.
 */
internal fun openDesktopDatabase(
  databaseFile: File,
  schema: SqlSchema<QueryResult.Value<Unit>>,
): SqlDriver {
  Files.createDirectories(databaseFile.absoluteFile.parentFile.toPath())

  val driver = JdbcSqliteDriver(
    url = "jdbc:sqlite:${databaseFile.absolutePath}",
    // Unlike the in-memory database, a file has a connection per thread. WAL lets them read while one writes.
    properties = Properties().apply { put("journal_mode", "WAL") },
  )

  // One transaction, so a first run that is interrupted leaves an empty file rather than part of a schema
  object : TransacterImpl(driver) {}.transaction {
    if (driver.userVersion() == 0L) {
      schema.create(driver).value
      driver.execute(identifier = null, sql = "PRAGMA user_version = ${schema.version}", parameters = 0)
    }
  }

  return driver
}

internal fun SqlDriver.userVersion(): Long = executeQuery(
  identifier = null,
  sql = "PRAGMA user_version",
  parameters = 0,
  mapper = { cursor ->
    cursor.next()
    QueryResult.Value(cursor.getLong(0) ?: 0L)
  },
).value
