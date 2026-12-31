package app.deckbox.db.user

import app.cash.sqldelight.TransacterImpl
import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.db.SqlSchema
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import app.deckbox.core.di.UserScope
import app.deckbox.core.session.UserSession
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn
import java.io.File
import java.nio.file.Files
import java.util.Properties

/**
 * The directory of the user databases: DeckBox's directory in the operating system's application-data directory. The
 * application component is given one, so that tests can use a temporary directory instead.
 */
data class DesktopUserDatabaseDirectory(val directory: File)

actual interface UserDatabasePlatformComponent {

  @SingleIn(UserScope::class)
  @Provides
  fun provideUserDatabaseDriver(
    directory: DesktopUserDatabaseDirectory,
    userSession: UserSession,
  ): UserDatabaseDriver = UserDatabaseDriver(openUserDatabase(File(directory.directory, userSession.databaseFileName)))
}

/**
 * Opens [databaseFile], creating it and its directory if they do not exist, at the version of [schema]. The version is
 * recorded in SQLite's `user_version`, as the Android and native drivers do.
 *
 * @throws IllegalStateException if a newer version of the app wrote the file, which is left as it is
 */
internal fun openUserDatabase(
  databaseFile: File,
  schema: SqlSchema<QueryResult.Value<Unit>> = UserDatabase.Schema,
): SqlDriver {
  Files.createDirectories(databaseFile.absoluteFile.parentFile.toPath())

  // Foreign keys are off while migrating. A migration that rebuilds a table drops the old one, which deletes its rows,
  // and with foreign keys on that would cascade to the rows of other tables.
  val migrator = createDriver(databaseFile, foreignKeys = false)
  try {
    migrator.bringTo(schema)
  } finally {
    migrator.close()
  }
  return createDriver(databaseFile, foreignKeys = true)
}

/** The driver opens a connection per thread or statement, and sets the properties on each of them. */
private fun createDriver(databaseFile: File, foreignKeys: Boolean): SqlDriver = JdbcSqliteDriver(
  url = "jdbc:sqlite:${databaseFile.absolutePath}",
  properties = Properties().apply {
    put("journal_mode", "WAL")
    put("foreign_keys", foreignKeys.toString())
    put("secure_delete", "true")
  },
)

/** In one transaction, so that an interrupted start leaves the file as it was. */
private fun SqlDriver.bringTo(schema: SqlSchema<QueryResult.Value<Unit>>) {
  object : TransacterImpl(this) {}.transaction {
    val version = userVersion()
    check(version <= schema.version) { "Database version $version is newer than ${schema.version}" }
    if (version == schema.version) return@transaction

    if (version == 0L) {
      schema.create(this@bringTo).value
    } else {
      schema.migrate(this@bringTo, version, schema.version).value
    }
    execute(identifier = null, sql = "PRAGMA user_version = ${schema.version}", parameters = 0)
  }
}

private fun SqlDriver.userVersion(): Long = executeQuery(
  identifier = null,
  sql = "PRAGMA user_version",
  parameters = 0,
  mapper = { cursor ->
    cursor.next()
    QueryResult.Value(cursor.getLong(0) ?: 0L)
  },
).value
