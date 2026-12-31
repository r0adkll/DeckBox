package app.deckbox.features.decks.api.screen

import app.deckbox.common.screens.CommonIgnoredOnParcel
import app.deckbox.common.screens.Presentation
import app.deckbox.core.games.Game
import app.deckbox.core.parcelize.Parcelize

@Parcelize
data class DeckTextImporterScreen(
  val game: Game,
) : ImportScreen(name = "DeckTextImporter()") {
  override val arguments get() = mapOf("game" to game)

  @CommonIgnoredOnParcel
  override val presentation: Presentation = Presentation(hideBottomNav = true)
}
