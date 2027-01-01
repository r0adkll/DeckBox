package app.deckbox.features.decks.api.screen

import app.deckbox.common.screens.OverlayScreen
import app.deckbox.core.games.Game
import app.deckbox.core.parcelize.Parcelize

@Parcelize
data class DeckPickerScreen(
  val game: Game,
) : OverlayScreen<DeckPickerScreen.Response>(name = "DeckPicker()") {
  override val arguments get() = mapOf("game" to game)

  sealed interface Response {
    /** @property name null, or blank, for a deck that the user has not named */
    data class Deck(val id: String, val name: String?) : Response
    data object NewDeck : Response
  }
}
