package app.deckbox.features.boosterpacks.ui.builder

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import app.deckbox.common.compose.widgets.CatalogStatus
import app.deckbox.core.cards.Card
import app.deckbox.core.cards.CardKey
import app.deckbox.core.coroutines.LoadState
import app.deckbox.core.decks.BoosterPack
import app.deckbox.features.decks.api.screen.DeckPickerScreen
import app.deckbox.games.api.DeckCounter
import app.deckbox.games.api.DeckSection
import app.deckbox.ui.pricing.ValueState
import com.slack.circuit.runtime.CircuitUiState
import kotlinx.collections.immutable.ImmutableList

/**
 * @property pack [LoadState.Error] also when there is no such pack
 * @property value what its cards are worth
 * @property catalog why no prices can be fetched
 */
@Stable
data class BoosterPackBuilderUiState(
  val pack: LoadState<out LoadedBoosterPack>,
  val value: ValueState,
  val catalog: CatalogStatus = CatalogStatus(),
  val eventSink: (BoosterPackBuilderUiEvent) -> Unit,
) : CircuitUiState

/**
 * @property sections every card of the pack, as its game arranges them
 * @property counters from its game
 */
@Immutable
data class LoadedBoosterPack(
  val boosterPack: BoosterPack,
  val sections: ImmutableList<DeckSection>,
  val counters: ImmutableList<DeckCounter>,
)

sealed interface BoosterPackBuilderUiEvent {
  data object NavigateBack : BoosterPackBuilderUiEvent

  /** Loads the pack again after that failed. */
  data object RetryPack : BoosterPackBuilderUiEvent
  data object AddCards : BoosterPackBuilderUiEvent
  data class CardClick(val card: Card) : BoosterPackBuilderUiEvent

  data object NewDeck : BoosterPackBuilderUiEvent
  data class EditName(val name: String) : BoosterPackBuilderUiEvent
  data class IncrementCard(val card: Card) : BoosterPackBuilderUiEvent
  data class DecrementCard(val card: CardKey) : BoosterPackBuilderUiEvent
  data class AddToDeck(val deck: DeckPickerScreen.Response.Deck) : BoosterPackBuilderUiEvent

  /** Fetches the prices of the pack's cards again, after that failed. */
  data object RetryValue : BoosterPackBuilderUiEvent

  /** Fetches old and missing prices. Offered in direct mode only, where it costs credits. */
  data object RefreshValue : BoosterPackBuilderUiEvent
  data object OpenDirectModeSettings : BoosterPackBuilderUiEvent
}
