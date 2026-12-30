package app.deckbox.db

import app.cash.sqldelight.db.SqlDriver
import app.deckbox.DeckBoxDatabase
import app.deckbox.core.di.AppScope
import me.tatarka.inject.annotations.Provides

actual interface SqlDelightDatabasePlatformComponent {

  @AppScope
  @Provides
  fun provideJvmSqlDriver(databaseFile: DesktopDatabaseFile): SqlDriver =
    openDesktopDatabase(databaseFile.file, DeckBoxDatabase.Schema)
}
