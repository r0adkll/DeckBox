package app.deckbox.expansions.screen

import app.deckbox.common.screens.BaseScreen
import app.deckbox.common.screens.GameScreen
import app.deckbox.core.games.Game
import app.deckbox.core.parcelize.Parcelize

@Parcelize
data class ExpansionsScreen(
  override val game: Game,
) : BaseScreen(name = "Expansions()"), GameScreen {
  override val arguments get() = mapOf("game" to game)
}
