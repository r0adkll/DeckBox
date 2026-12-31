package app.deckbox.features.decks.api.screen

import app.deckbox.common.screens.OverlayScreen
import app.deckbox.core.model.Deck as DeckModel
import app.deckbox.core.parcelize.Parcelize

@Parcelize
class DeckPickerScreen : OverlayScreen<DeckPickerScreen.Response>(name = "DeckPicker()") {

  sealed interface Response {
    data class Deck(val deck: DeckModel) : Response
    data object NewDeck : Response
  }
}
