package app.deckbox.features.settings.impl

import app.deckbox.core.di.AppScope
import app.deckbox.core.games.Game
import app.deckbox.games.api.GameDefinition
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Provides

/** The languages that can be switched on. */
fun interface OfferedLanguages {

  /** The language codes of [game], or none for a game that is not in the build. */
  fun of(game: Game): List<String>
}

@ContributesTo(AppScope::class)
interface OfferedLanguagesComponent {

  // GAP: design 0005 also drops a language when `/v1/config` stops listing it. When a repository exposes that config,
  // limit the languages by it here. They can then change while the app runs, so this has to become a flow.
  @Provides
  fun provideOfferedLanguages(gameDefinitions: Map<Game, GameDefinition>): OfferedLanguages =
    OfferedLanguages { game -> gameDefinitions[game]?.capabilities?.languages.orEmpty() }
}
