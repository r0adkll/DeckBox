package app.deckbox.ui.decks.importer

import androidx.compose.runtime.Stable
import androidx.compose.ui.text.input.TextFieldValue
import com.slack.circuit.runtime.CircuitUiEvent
import com.slack.circuit.runtime.CircuitUiState

/**
 * @property textField the text, with the parts of each line styled by whether its card was found or is not looked up yet
 * @property isLoading whether the text as it is now was not read yet
 * @property isImportEnabled whether the text can be imported, if need be after looking up the cards that are not stored
 */
@Stable
data class DeckTextImporterUiState(
  val textField: TextFieldValue,
  val isLoading: Boolean,
  val isImportEnabled: Boolean,
  val eventSink: (DeckTextImporterUiEvent) -> Unit,
) : CircuitUiState

sealed interface DeckTextImporterUiEvent : CircuitUiEvent {
  data object NavigateBack : DeckTextImporterUiEvent
  data object Import : DeckTextImporterUiEvent
  data object ClearInput : DeckTextImporterUiEvent
  data class TextFieldUpdated(val field: TextFieldValue) : DeckTextImporterUiEvent
  data class OpenUrl(val url: String) : DeckTextImporterUiEvent
}
