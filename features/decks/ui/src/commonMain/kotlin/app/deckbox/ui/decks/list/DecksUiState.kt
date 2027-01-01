package app.deckbox.ui.decks.list

import androidx.compose.runtime.Stable
import app.deckbox.core.games.Game
import app.deckbox.core.settings.DeckCardConfig
import app.deckbox.core.settings.SortOption
import app.deckbox.features.decks.api.ui.events.DeckCardEvent
import app.deckbox.features.decks.api.user.DeckSummary
import app.deckbox.games.api.DeckFormat
import com.slack.circuit.runtime.CircuitUiEvent
import com.slack.circuit.runtime.CircuitUiState
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableMap

/**
 * @property isFailed whether the decks could not be read, so that having none does not mean that there are none
 * @property formatTags by deck id, of the decks that have been on screen and have one
 * @property isTextExportWarningShown whether to warn, before a deck is exported as text, that other tools may not read
 * the lines of its Japanese cards
 */
@Stable
data class DecksUiState(
  val game: Game,
  val isLoading: Boolean = false,
  val isFailed: Boolean = false,
  val deckCardConfig: DeckCardConfig,
  val deckSortOrder: SortOption,
  val decks: ImmutableList<DeckSummary>,
  val formatTags: ImmutableMap<String, DeckFormat>,
  val isTextExportWarningShown: Boolean = false,
  val eventSink: (DecksUiEvent) -> Unit,
) : CircuitUiState

sealed interface DecksUiEvent : CircuitUiEvent {
  /** Loads the decks again after they failed. */
  data object Retry : DecksUiEvent
  data object CreateNewDeck : DecksUiEvent
  data object OpenAppSettings : DecksUiEvent
  data object ImportDeck : DecksUiEvent
  data object ConfirmTextExport : DecksUiEvent
  data object DismissTextExport : DecksUiEvent
  data class ChangeSortOrder(val sortOrder: SortOption) : DecksUiEvent

  /** The decks that are on screen now, by id. Only these are checked for their tags. */
  data class DecksShown(val deckIds: Set<String>) : DecksUiEvent
  data class CardEvent(val deckId: String, val event: DeckCardEvent) : DecksUiEvent
}
