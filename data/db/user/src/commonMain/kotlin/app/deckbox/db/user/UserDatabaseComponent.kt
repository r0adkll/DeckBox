package app.deckbox.db.user

import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlDriver
import app.deckbox.core.di.UserScope
import app.deckbox.core.logging.LogPriority
import app.deckbox.core.logging.bark
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn
import kotlin.jvm.JvmInline

/**
 * The stored id of the user's session, which names their database file. Design 0001, section 5, and design 0005,
 * section 2. The graph that uses this module provides it.
 *
 * Whoever creates a new id must have it on disk before providing it here. If the app ended after the database file was
 * created and before the id was saved, the next start would use another id, and the user's data would seem lost. This
 * module cannot check that.
 */
@JvmInline
value class UserDatabaseSessionId(val value: String) {
  init {
    require(value.isNotEmpty() && value.all { it in 'a'..'z' || it in 'A'..'Z' || it in '0'..'9' || it == '-' }) {
      "Not usable in a file name: '$value'"
    }
  }

  internal val fileName: String get() = "user-$value.db"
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
