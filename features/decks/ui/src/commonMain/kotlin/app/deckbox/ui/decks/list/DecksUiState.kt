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
 * @property formatTags by deck id, of the decks that have been on screen and have one
 */
@Stable
data class DecksUiState(
  val game: Game,
  val isLoading: Boolean = false,
  val deckCardConfig: DeckCardConfig,
  val deckSortOrder: SortOption,
  val decks: ImmutableList<DeckSummary>,
  val formatTags: ImmutableMap<String, DeckFormat>,
  val eventSink: (DecksUiEvent) -> Unit,
) : CircuitUiState

sealed interface DecksUiEvent : CircuitUiEvent {
  data object CreateNewDeck : DecksUiEvent
  data object OpenAppSettings : DecksUiEvent
  data object ImportDeck : DecksUiEvent
  data class ChangeSortOrder(val sortOrder: SortOption) : DecksUiEvent

  /** The decks that are on screen now, by id. Only these are checked for their tags. */
  data class DecksShown(val deckIds: Set<String>) : DecksUiEvent
  data class CardEvent(val deckId: String, val event: DeckCardEvent) : DecksUiEvent
}
