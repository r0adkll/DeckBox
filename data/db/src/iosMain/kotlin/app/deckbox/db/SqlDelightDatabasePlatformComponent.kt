package app.deckbox.db

import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.native.NativeSqliteDriver
import app.deckbox.DeckBoxDatabase
import app.deckbox.core.di.AppScope
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn

actual interface SqlDelightDatabasePlatformComponent {

  @SingleIn(AppScope::class)
  @Provides
  fun provideNativeSqlDriver(): SqlDriver = NativeSqliteDriver(DeckBoxDatabase.Schema, "deckbox.db")
}
