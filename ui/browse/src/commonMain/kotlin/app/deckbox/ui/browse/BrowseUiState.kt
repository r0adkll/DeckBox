package app.deckbox.ui.browse

import androidx.compose.runtime.Stable
import androidx.paging.PagingData
import app.deckbox.common.compose.widgets.CatalogStatus
import app.deckbox.common.compose.widgets.LanguageScope
import app.deckbox.core.cards.Card
import app.deckbox.core.cards.CardKey
import app.deckbox.core.games.Game
import app.deckbox.core.settings.CardGridStyle
import app.deckbox.games.api.Label
import app.deckbox.ui.filter.sheet.FilterUiState
import com.slack.circuit.runtime.CircuitUiEvent
import com.slack.circuit.runtime.CircuitUiState
import kotlinx.coroutines.flow.Flow

/**
 * @property isEditing whether a tap adds the card to a deck or booster pack, instead of opening it
 * @property typedQuery the text in the search field; null for none
 * @property query the text that [cards] were searched with; null for none
 * @property isFiltered whether [cards] were searched with filters of the user
 * @property isSearchPending whether the user has changed the search, and [cards] are still those of the one before. They
 * must make no request then. What is in [filterUiState] is already changed
 * @property languageScope the language of [cards]; null while the game has only one language on
 * @property showJapaneseTip whether to say that Japanese cards can be switched on
 * @property picker words the part of the search that the user cannot change; null when there is none
 * @property cards the same instance until the search changes
 * @property catalog why no cards can be fetched, and whether those shown can be refreshed
 * @property counts the copies of each card in the deck or booster pack
 */
@Stable
data class BrowseUiState(
  val game: Game,
  val isEditing: Boolean,
  val typedQuery: String?,
  val query: String?,
  val isFiltered: Boolean,
  val isSearchPending: Boolean,
  val languageScope: LanguageScope?,
  val showJapaneseTip: Boolean,
  val picker: Label?,
  val filterUiState: FilterUiState,
  val cards: Flow<PagingData<Card>>,
  val catalog: CatalogStatus = CatalogStatus(),
  val counts: Map<CardKey, Int>,
  val cardGridStyle: CardGridStyle,
  val eventSink: (BrowseUiEvent) -> Unit,
) : CircuitUiState

sealed interface BrowseUiEvent : CircuitUiEvent {
  data class CardClicked(val card: Card) : BrowseUiEvent
  data class CardLongClicked(val card: Card) : BrowseUiEvent
  data class GridStyleChanged(val style: CardGridStyle) : BrowseUiEvent
  data class SearchUpdated(val query: String?) : BrowseUiEvent
  data object SearchCleared : BrowseUiEvent

  /** Searches in another language, here and wherever else the game's catalog is shown. */
  data class LanguageChanged(val language: String) : BrowseUiEvent

  /** Opens the setting that the tip about Japanese cards is about. The tip stays until it is used or dismissed. */
  data object OpenLanguageSettings : BrowseUiEvent

  /** Opens the settings of the user's own Scrydex key and of the daily credit limit. */
  data object OpenDirectModeSettings : BrowseUiEvent

  data object JapaneseTipDismissed : BrowseUiEvent
  data object NavigateBack : BrowseUiEvent
}
