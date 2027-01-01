package app.deckbox.ui.decks.picker

import androidx.compose.runtime.Immutable
import app.deckbox.features.decks.api.user.DeckSummary
import com.slack.circuit.runtime.CircuitUiState
import kotlinx.collections.immutable.ImmutableList

/** @property isFailed whether the decks could not be read, so that having none does not mean that there are none */
@Immutable
data class DeckPickerUiState(
  val isLoading: Boolean,
  val isFailed: Boolean,
  val decks: ImmutableList<DeckSummary>,
  val eventSink: (DeckPickerUiEvent) -> Unit,
) : CircuitUiState

sealed interface DeckPickerUiEvent {
  data object Close : DeckPickerUiEvent

  /** Loads the decks again after they failed. */
  data object Retry : DeckPickerUiEvent
  data object NewDeck : DeckPickerUiEvent
  data class DeckPicked(val deck: DeckSummary) : DeckPickerUiEvent
}
