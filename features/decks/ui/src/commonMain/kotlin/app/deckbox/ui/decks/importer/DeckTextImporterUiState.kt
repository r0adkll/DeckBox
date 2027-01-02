package app.deckbox.ui.decks.importer

import androidx.compose.runtime.Stable
import androidx.compose.ui.text.input.TextFieldValue
import app.deckbox.common.compose.widgets.CatalogStatus
import app.deckbox.features.decks.api.import.LookUpCost
import com.slack.circuit.runtime.CircuitUiEvent
import com.slack.circuit.runtime.CircuitUiState
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

/**
 * @property textField the text, with the parts of each line styled by whether its card was found or is not looked up yet
 * @property isLoading whether the text as it is now was not read yet
 * @property isImportEnabled whether the text can be imported, if need be after looking up the cards that are not stored
 * @property lookUpCost what looking up those cards costs, for both the import and the retry. Null if nothing has
 * to be looked up, or if that costs nothing
 * @property isLookUpFailed whether cards of the text could not be looked up, which says nothing about whether they exist
 * @property catalog why they cannot be
 * @property unmatchedLines the lines of the text for which no card has both the name and the number
 */
@Stable
data class DeckTextImporterUiState(
  val textField: TextFieldValue,
  val isLoading: Boolean,
  val isImportEnabled: Boolean,
  val lookUpCost: LookUpCost? = null,
  val isLookUpFailed: Boolean = false,
  val catalog: CatalogStatus = CatalogStatus(),
  val unmatchedLines: ImmutableList<String> = persistentListOf(),
  val eventSink: (DeckTextImporterUiEvent) -> Unit,
) : CircuitUiState

sealed interface DeckTextImporterUiEvent : CircuitUiEvent {
  data object NavigateBack : DeckTextImporterUiEvent
  data object Import : DeckTextImporterUiEvent

  /** Looks up the cards of the text again after that failed, without importing them. In direct mode it costs credits. */
  data object RetryLookUp : DeckTextImporterUiEvent
  data object OpenDirectModeSettings : DeckTextImporterUiEvent
  data object ClearInput : DeckTextImporterUiEvent
  data class TextFieldUpdated(val field: TextFieldValue) : DeckTextImporterUiEvent
  data class OpenUrl(val url: String) : DeckTextImporterUiEvent
}
