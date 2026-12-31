package app.deckbox.games.api

import app.deckbox.core.games.Game
import dev.zacsweers.metro.Inject

/**
 * The definitions of the games in this build, for presenters and repositories to inject.
 *
 * Take this, not the `Map<Game, GameDefinition>` it is made from: with Metro 1.6.1, a presenter's generated Circuit
 * factory fails with a ClassCastException when a multibound map is injected into it directly.
 */
@Inject
class GameDefinitions(private val definitions: Map<Game, GameDefinition>) {

  /** Every definition, in the order [Game] declares the games. */
  val all: List<GameDefinition> = Game.entries.mapNotNull { definitions[it] }

  /** The definition of [game], or null when this build has none. */
  operator fun get(game: Game): GameDefinition? = definitions[game]
}
