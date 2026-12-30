package app.deckbox.db

import app.cash.sqldelight.db.SqlDriver
import app.deckbox.DeckBoxDatabase
import app.deckbox.core.di.AppScope
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn

actual interface SqlDelightDatabasePlatformComponent {

  @SingleIn(AppScope::class)
  @Provides
  fun provideJvmSqlDriver(databaseFile: DesktopDatabaseFile): SqlDriver =
    openDesktopDatabase(databaseFile.file, DeckBoxDatabase.Schema)
}
