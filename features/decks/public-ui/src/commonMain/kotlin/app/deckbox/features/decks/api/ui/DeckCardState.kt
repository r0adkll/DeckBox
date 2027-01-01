package app.deckbox.features.decks.api.ui

import androidx.compose.runtime.Immutable
import app.deckbox.features.decks.api.user.DeckSummary

/**
 * What a [DeckCard] shows.
 *
 * @property formatTag the name of the deck's format, or null for a deck without a format tag
 * @property exportOptions the card has no export button when there are none
 */
@Immutable
data class DeckCardState(
  val summary: DeckSummary,
  val formatTag: String? = null,
  val exportOptions: List<DeckExportOption> = DeckExportOption.entries,
)
