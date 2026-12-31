package app.deckbox.db.user

import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlDriver
import app.deckbox.core.di.UserScope
import app.deckbox.core.logging.LogPriority
import app.deckbox.core.logging.bark
import app.deckbox.core.session.UserSession
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn

/**
 * The name of the session's database file. Design 0001, section 5.
 *
 * The session id must be on disk before this file is created. If the app ended in between, the next start would use
 * another id, and the user's data would seem lost. That is up to whoever creates the id: this module cannot check it.
 */
internal val UserSession.databaseFileName: String
  get() {
    require(id.isNotEmpty() && id.all { it in 'a'..'z' || it in 'A'..'Z' || it in '0'..'9' || it == '-' }) {
      "Session id not usable in a file name: '$id'"
    }
    return "user-$id.db"
  }

/** The driver of the user database. A type of its own, because `AppScope` binds a [SqlDriver] for other data. */
class UserDatabaseDriver(val driver: SqlDriver)

/** Provides the [UserDatabaseDriver] of each platform. */
expect interface UserDatabasePlatformComponent

@ContributesTo(UserScope::class)
interface UserDatabaseComponent : UserDatabasePlatformComponent {

  @SingleIn(UserScope::class)
  @Provides
  fun provideUserDatabase(userDatabaseDriver: UserDatabaseDriver): UserDatabase {
    // Before the first query, so that text deleted in an earlier run does not stay in the write-ahead log
    if (!userDatabaseDriver.driver.truncateWriteAheadLog()) {
      bark("UserDatabase", LogPriority.WARN) { "The write-ahead log could not be truncated" }
    }
    return createUserDatabase(userDatabaseDriver.driver)
  }
}

/**
 * Moves the write-ahead log into the database file and empties it. Design 0001, section 5.4.
 *
 * @return false if something is still reading or writing, in which case the log may keep its content
 */
fun SqlDriver.truncateWriteAheadLog(): Boolean = executeQuery(
  identifier = null,
  sql = "PRAGMA wal_checkpoint(TRUNCATE)",
  parameters = 0,
  mapper = { cursor ->
    cursor.next()
    // The first column is 1 when the checkpoint was blocked
    QueryResult.Value(cursor.getLong(0) == 0L)
  },
).value
