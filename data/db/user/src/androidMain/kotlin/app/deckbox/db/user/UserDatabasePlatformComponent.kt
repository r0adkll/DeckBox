package app.deckbox.db.user

import android.app.Application
import android.content.Context
import androidx.sqlite.db.SupportSQLiteDatabase
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.android.AndroidSqliteDriver
import app.deckbox.core.di.UserScope
import app.deckbox.core.session.UserSession
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn

actual interface UserDatabasePlatformComponent {

  @SingleIn(UserScope::class)
  @Provides
  fun provideUserDatabaseDriver(
    application: Application,
    userSession: UserSession,
  ): UserDatabaseDriver = UserDatabaseDriver(openUserDatabase(application, userSession.databaseFileName))
}

internal fun openUserDatabase(context: Context, fileName: String): SqlDriver = AndroidSqliteDriver(
  schema = UserDatabase.Schema,
  context = context,
  name = fileName,
  callback = object : AndroidSqliteDriver.Callback(UserDatabase.Schema) {
    override fun onConfigure(db: SupportSQLiteDatabase) {
      db.enableWriteAheadLogging()
      // `execSQL` would reach only one connection of the pool
      db.execPerConnectionSQL("PRAGMA secure_delete = ON", null)
    }

    // Not in `onConfigure`, because migrations run in between. One that rebuilds a table drops the old one, which
    // deletes its rows, and with foreign keys on that would cascade to the rows of other tables.
    override fun onOpen(db: SupportSQLiteDatabase) {
      db.setForeignKeyConstraintsEnabled(true)
    }
  },
)
