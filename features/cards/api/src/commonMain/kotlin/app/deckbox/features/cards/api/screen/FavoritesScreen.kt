package app.deckbox.features.cards.api.screen

import app.deckbox.common.screens.BaseScreen
import app.deckbox.common.screens.CommonIgnoredOnParcel
import app.deckbox.common.screens.GameScreen
import app.deckbox.common.screens.Presentation
import app.deckbox.core.games.Game
import app.deckbox.core.parcelize.Parcelize

/** The user's favorites of [game], in every language. Design 0006, section 2. */
@Parcelize
data class FavoritesScreen(
  override val game: Game,
) : BaseScreen(name = "Favorites()"), GameScreen {
  override val arguments get() = mapOf("game" to game)

  /** Beside the list of expansions, which opens it, as an expansion is. */
  @CommonIgnoredOnParcel
  override val presentation = Presentation(isDetailScreen = true)
}
