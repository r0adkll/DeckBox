package app.deckbox.ui.expansions.detail

import androidx.compose.runtime.Stable
import androidx.paging.PagingData
import app.deckbox.common.compose.widgets.CatalogStatus
import app.deckbox.common.compose.widgets.RetryOption
import app.deckbox.core.cards.Card
import app.deckbox.core.cards.CardKey
import app.deckbox.core.cards.Expansion
import app.deckbox.core.coroutines.LoadState
import app.deckbox.core.games.Game
import app.deckbox.core.settings.CardGridStyle
import app.deckbox.ui.filter.sheet.FilterUiState
import com.slack.circuit.runtime.CircuitUiEvent
import com.slack.circuit.runtime.CircuitUiState
import kotlinx.coroutines.flow.Flow

/**
 * @property cards those of the expansion that match the filter, and the same instance until the filter changes.
 * Collecting them can make a request, so that waits until [expansion] is loaded
 * @property retry what [ExpansionDetailUiEvent.Retry] costs, when [expansion] failed
 * @property catalog why nothing can be fetched, and whether the cards shown can be refreshed
 * @property collected how many copies of a card the user owns, for those they own
 * @property collectedCards how many different cards of the expansion the user owns
 * @property filterUiState null when this build cannot search the game by expansion, so there is no filter
 */
@Stable
data class ExpansionDetailUiState(
  val game: Game,
  val expansion: LoadState<out Expansion>,
  val retry: RetryOption = RetryOption.Free,
  val cards: Flow<PagingData<Card>>,
  val catalog: CatalogStatus = CatalogStatus(),
  val collected: Map<CardKey, Int>,
  val collectedCards: Int,
  val filterUiState: FilterUiState?,
  val cardGridStyle: CardGridStyle,
  val eventSink: (ExpansionDetailUiEvent) -> Unit,
) : CircuitUiState

sealed interface ExpansionDetailUiEvent : CircuitUiEvent {
  data object NavigateBack : ExpansionDetailUiEvent

  /** Loads the expansion again after it failed. */
  data object Retry : ExpansionDetailUiEvent

  /** Opens the settings of the user's own Scrydex key and of the daily credit limit. */
  data object OpenDirectModeSettings : ExpansionDetailUiEvent
  data class CardSelected(val card: Card) : ExpansionDetailUiEvent
  data class ChangeGridStyle(val style: CardGridStyle) : ExpansionDetailUiEvent
}
