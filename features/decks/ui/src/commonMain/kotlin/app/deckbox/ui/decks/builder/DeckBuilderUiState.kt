package app.deckbox.ui.decks.builder

import androidx.compose.runtime.Stable
import app.deckbox.core.cards.Card
import app.deckbox.core.cards.CardKey
import app.deckbox.core.coroutines.LoadState
import app.deckbox.core.decks.Deck
import app.deckbox.features.decks.api.user.UserDeckRepository.Companion.MAIN_BOARD
import app.deckbox.games.api.DeckCounter
import app.deckbox.games.api.DeckFormat
import app.deckbox.games.api.DeckSection
import app.deckbox.games.api.Validation
import com.slack.circuit.runtime.CircuitUiEvent
import com.slack.circuit.runtime.CircuitUiState
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableMap

/**
 * @property formatTag the format every card is legal in; null for none, as for a game without legality data
 * @property suggestedCards the stored cards among those that the tips of [sections] suggest
 */
@Stable
data class DeckBuilderUiState(
  val session: DeckSession,
  val formatTag: DeckFormat?,
  val sections: LoadState<out ImmutableList<DeckSection>>,
  val counters: ImmutableList<DeckCounter>,
  val suggestedCards: ImmutableMap<CardKey, Card>,
  val validation: LoadState<out Validation>,
  val eventSink: (DeckBuilderUiEvent) -> Unit,
) : CircuitUiState {

  /** A deck whose check failed is not valid either. */
  val isMarkedInvalid: Boolean
    get() = when (validation) {
      LoadState.Loading -> false
      LoadState.Error -> true
      is LoadState.Loaded -> !validation.data.isValid
    }
}

@Stable
sealed interface DeckSession {
  fun deckOrNull(): Deck?

  data object Loading : DeckSession {
    override fun deckOrNull(): Deck? = null
  }

  data class Loaded(val deck: Deck) : DeckSession {
    override fun deckOrNull(): Deck = deck
  }

  /** There is no such deck, as after an unchanged new one was lost with the process. The builder closes. */
  data object Missing : DeckSession {
    override fun deckOrNull(): Deck? = null
  }

  /** It could not be read. */
  data object Error : DeckSession {
    override fun deckOrNull(): Deck? = null
  }
}

sealed interface DeckBuilderUiEvent : CircuitUiEvent {
  data object NavigateBack : DeckBuilderUiEvent

  /** @property pickerId the game's picker whose cards are offered; null for every card */
  data class AddCards(val board: String = MAIN_BOARD, val pickerId: String? = null) : DeckBuilderUiEvent
  data class CardClick(val card: Card) : DeckBuilderUiEvent

  data class EditName(val name: String) : DeckBuilderUiEvent
  data class EditDescription(val description: String) : DeckBuilderUiEvent

  data class IncrementCard(val card: Card, val amount: Int = 1) : DeckBuilderUiEvent
  data class DecrementCard(val card: CardKey) : DeckBuilderUiEvent
  data class AddBoosterPack(val packId: String) : DeckBuilderUiEvent
  data object NewBoosterPack : DeckBuilderUiEvent
}
