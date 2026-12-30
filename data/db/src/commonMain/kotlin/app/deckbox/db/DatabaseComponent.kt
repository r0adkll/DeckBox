package app.deckbox.db

import app.deckbox.DeckBoxDatabase
import app.deckbox.core.di.AppScope
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn

expect interface SqlDelightDatabasePlatformComponent

@ContributesTo(AppScope::class)
interface DatabaseComponent : SqlDelightDatabasePlatformComponent {
  @SingleIn(AppScope::class)
  @Provides
  fun provideSqlDelightDatabase(
    factory: DatabaseFactory,
  ): DeckBoxDatabase = factory.build()
}
