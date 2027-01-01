package app.deckbox.sharing.api

import app.deckbox.core.decks.Deck

sealed interface ShareAction

data class DeckShareAction(
  val deck: Deck,
  val type: ExportType,
) : ShareAction {

  enum class ExportType {
    Text,
    Image,
  }
}
