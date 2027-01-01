package app.deckbox.ui.decks.picker

import androidx.compose.runtime.Immutable
import app.deckbox.features.decks.api.user.DeckSummary
import com.slack.circuit.runtime.CircuitUiState
import kotlinx.collections.immutable.ImmutableList

@Immutable
data class DeckPickerUiState(
  val isLoading: Boolean,
  val decks: ImmutableList<DeckSummary>,
  val eventSink: (DeckPickerUiEvent) -> Unit,
) : CircuitUiState

sealed interface DeckPickerUiEvent {
  data object Close : DeckPickerUiEvent
  data object NewDeck : DeckPickerUiEvent
  data class DeckPicked(val deck: DeckSummary) : DeckPickerUiEvent
}
