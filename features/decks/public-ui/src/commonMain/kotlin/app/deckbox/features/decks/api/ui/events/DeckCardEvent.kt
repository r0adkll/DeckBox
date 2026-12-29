package app.deckbox.features.decks.api.ui.events

import app.deckbox.features.decks.api.ui.DeckExportOption

sealed interface DeckCardEvent {
  // Header
  data class Export(val option: DeckExportOption) : DeckCardEvent

  // Actions
  data object Delete : DeckCardEvent
  data object Duplicate : DeckCardEvent

  // General
  data object Clicked : DeckCardEvent
}
