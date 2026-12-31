package app.deckbox.db.user

import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.native.NativeSqliteDriver
import app.deckbox.core.di.UserScope
import app.deckbox.core.session.UserSession
import co.touchlab.sqliter.DatabaseConfiguration
import co.touchlab.sqliter.longForQuery
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn

actual interface UserDatabasePlatformComponent {

  @SingleIn(UserScope::class)
  @Provides
  fun provideUserDatabaseDriver(
    userSession: UserSession,
  ): UserDatabaseDriver = UserDatabaseDriver(openUserDatabase(userSession.databaseFileName))
}

/** @param configure changes the configuration of every connection; for tests */
internal fun openUserDatabase(
  fileName: String,
  configure: (DatabaseConfiguration) -> DatabaseConfiguration = { it },
): SqlDriver {
  // Foreign keys are off while migrating. A migration that rebuilds a table drops the old one, which deletes its rows,
  // and with foreign keys on that would cascade to the rows of other tables. The driver sets them before it migrates.
  val migrator = createDriver(fileName, foreignKeys = false, configure)
  try {
    // The driver connects, and so migrates, at the first query
    migrator.executeQuery(
      identifier = null,
      sql = "PRAGMA user_version",
      mapper = { cursor -> cursor.next() },
      parameters = 0,
    )
  } finally {
    migrator.close()
  }
  return createDriver(fileName, foreignKeys = true, configure)
}

private fun createDriver(
  fileName: String,
  foreignKeys: Boolean,
  configure: (DatabaseConfiguration) -> DatabaseConfiguration,
): SqlDriver = NativeSqliteDriver(
  schema = UserDatabase.Schema,
  name = fileName,
  onConfiguration = { configuration ->
    configure(
      configuration.copy(
        extendedConfig = configuration.extendedConfig.copy(foreignKeyConstraints = foreignKeys),
        lifecycleConfig = configuration.lifecycleConfig.copy(
          onCreateConnection = { connection ->
            // Read as a query, because the pragma returns its new value
            connection.longForQuery("PRAGMA secure_delete = ON")
          },
        ),
      ),
    )
  },
)
