package app.deckbox.features.cards.ui.favorites

import androidx.compose.runtime.Stable
import app.deckbox.core.cards.Card
import app.deckbox.core.cards.CardKey
import app.deckbox.core.coroutines.LoadState
import app.deckbox.core.settings.CardGridStyle
import com.slack.circuit.runtime.CircuitUiEvent
import com.slack.circuit.runtime.CircuitUiState

/**
 * @property cards the one marked last first
 * @property collected how many copies of a card the user owns, for those they own
 */
@Stable
data class FavoritesUiState(
  val cards: LoadState<out List<Card>>,
  val collected: Map<CardKey, Int>,
  val cardGridStyle: CardGridStyle,
  val eventSink: (FavoritesUiEvent) -> Unit,
) : CircuitUiState

sealed interface FavoritesUiEvent : CircuitUiEvent {
  data object NavigateBack : FavoritesUiEvent
  data class CardClick(val card: Card) : FavoritesUiEvent
}
