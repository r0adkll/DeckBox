package app.deckbox.ui.expansions.list

import androidx.compose.runtime.Stable
import app.deckbox.common.compose.widgets.CatalogStatus
import app.deckbox.common.compose.widgets.LanguageScope
import app.deckbox.common.compose.widgets.RetryOption
import app.deckbox.core.cards.Expansion
import app.deckbox.core.cards.ExpansionKey
import app.deckbox.core.coroutines.LoadState
import app.deckbox.core.games.Game
import app.deckbox.core.settings.ExpansionCardStyle
import app.deckbox.games.api.ExpansionGroup
import com.slack.circuit.runtime.CircuitUiEvent
import com.slack.circuit.runtime.CircuitUiState

/**
 * @property languageScope the language of the expansions; null while the game has only one language on
 * @property groups the expansions that match [query], as the game groups them
 * @property retry what [ExpansionsUiEvent.Retry] costs, when [groups] failed
 * @property catalog why nothing can be fetched, and whether the list can be refreshed
 * @property collectedCards how many different cards of an expansion the user owns, for those with any
 */
@Stable
data class ExpansionsUiState(
  val game: Game,
  val languageScope: LanguageScope?,
  val groups: LoadState<out List<ExpansionGroup>>,
  val retry: RetryOption = RetryOption.Free,
  val catalog: CatalogStatus = CatalogStatus(),
  val collectedCards: Map<ExpansionKey, Int>,
  val expansionCardStyle: ExpansionCardStyle,
  val query: String?,
  val hasFavorites: Boolean,
  val eventSink: (ExpansionsUiEvent) -> Unit,
) : CircuitUiState

sealed interface ExpansionsUiEvent : CircuitUiEvent {
  /** Loads the expansions again after they failed. */
  data object Retry : ExpansionsUiEvent

  /** Fetches the stored list again. Offered in direct mode only, where it costs credits. */
  data object Refresh : ExpansionsUiEvent

  /** Opens the settings of the user's own Scrydex key and of the daily credit limit. */
  data object OpenDirectModeSettings : ExpansionsUiEvent
  data class ChangeCardStyle(val style: ExpansionCardStyle) : ExpansionsUiEvent
  data class ExpansionClicked(val expansion: Expansion) : ExpansionsUiEvent
  data class SearchUpdated(val query: String?) : ExpansionsUiEvent
  data object SearchCleared : ExpansionsUiEvent

  /** Lists the expansions of another language, here and wherever else the game's catalog is shown. */
  data class LanguageChanged(val language: String) : ExpansionsUiEvent
  data object FavoritesClick : ExpansionsUiEvent
}
