package app.deckbox.features.decks.api.screen

import app.deckbox.common.screens.BaseScreen
import app.deckbox.common.screens.GameScreen
import app.deckbox.core.games.Game
import app.deckbox.core.parcelize.Parcelize

@Parcelize
data class DecksScreen(
  override val game: Game,
) : BaseScreen(name = "Decks()"), GameScreen {
  override val arguments get() = mapOf("game" to game)
}
