package app.deckbox.features.settings.ui

import app.deckbox.core.games.Game
import app.deckbox.features.settings.api.GameSettings.Companion.ENGLISH
import app.deckbox.games.api.GameDefinition
import dev.zacsweers.metro.Inject

/**
 * The games of this build and what each offers to switch on.
 *
 * [SettingsPresenter] takes this, not the map of definitions: with Metro 1.6.1, a presenter's generated Circuit
 * factory fails with a ClassCastException when a multibound map is injected into it directly.
 */
@Inject
class OfferedGames(gameDefinitions: Map<Game, GameDefinition>) {

  /** Language codes by game, in the order they are listed: English is first. */
  val languages: Map<Game, List<String>> = Game.entries
    .mapNotNull { gameDefinitions[it] }
    .associate { it.game to (listOf(ENGLISH) + it.capabilities.languages).distinct() }
}
