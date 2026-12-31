package app.deckbox.shared.root

import app.deckbox.core.games.Game
import app.deckbox.features.decks.api.screen.DecksScreen
import com.slack.circuit.runtime.screen.Screen

/**
 * The back stack of a fresh start, for every platform's entry point. A restored stack wins over it.
 *
 * Until there is a second game (Phase 4) it is always Pokémon's.
 */
fun firstBackStack(): List<Screen> = listOf(DecksScreen(Game.Pokemon))
