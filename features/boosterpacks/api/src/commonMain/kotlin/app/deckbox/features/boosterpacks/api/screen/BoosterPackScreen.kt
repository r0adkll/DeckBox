package app.deckbox.features.boosterpacks.api.screen

import app.deckbox.common.screens.BaseScreen
import app.deckbox.common.screens.GameScreen
import app.deckbox.core.games.Game
import app.deckbox.core.parcelize.Parcelize

@Parcelize
data class BoosterPackScreen(
  override val game: Game,
) : BaseScreen(name = "BoosterPack()"), GameScreen {
  override val arguments get() = mapOf("game" to game)
}
