package app.deckbox.ui.decks.builder

import androidx.compose.runtime.Stable
import app.deckbox.common.compose.widgets.CatalogStatus
import app.deckbox.common.compose.widgets.builder.BuilderMark
import app.deckbox.core.cards.Card
import app.deckbox.core.cards.CardKey
import app.deckbox.core.coroutines.LoadState
import app.deckbox.core.decks.Deck
import app.deckbox.features.decks.api.user.UserDeckRepository.Companion.MAIN_BOARD
import app.deckbox.games.api.DeckCounter
import app.deckbox.games.api.DeckFormat
import app.deckbox.games.api.DeckSection
import app.deckbox.ui.pricing.ValueState
import com.slack.circuit.runtime.CircuitUiEvent
import com.slack.circuit.runtime.CircuitUiState
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableMap

/**
 * @property formatTag the format every card is legal in; null for none, as for a game without legality data
 * @property suggestedCards the stored cards among those that the tips of [sections] suggest
 * @property value what the cards of every board are worth
 * @property catalog why no prices can be fetched
 */
@Stable
data class DeckBuilderUiState(
  val session: DeckSession,
  val formatTag: DeckFormat?,
  val sections: LoadState<out ImmutableList<DeckSection>>,
  val counters: ImmutableList<DeckCounter>,
  val suggestedCards: ImmutableMap<CardKey, Card>,
  val check: LoadState<out DeckCheck>,
  val value: ValueState,
  val catalog: CatalogStatus = CatalogStatus(),
  val eventSink: (DeckBuilderUiEvent) -> Unit,
) : CircuitUiState {

  /** What the builder's header warns of. A check that failed has checked nothing. */
  val mark: BuilderMark?
    get() = when (check) {
      LoadState.Loading -> null
      LoadState.Error -> BuilderMark.Unchecked
      is LoadState.Loaded -> when {
        check.data.isValid -> null
        check.data.problems.isNotEmpty() -> BuilderMark.Problems
        else -> BuilderMark.Unchecked
      }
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

  /** Loads the deck again after that failed. */
  data object RetryDeck : DeckBuilderUiEvent

  /** Fetches the prices of the deck's cards again, after that failed. */
  data object RetryValue : DeckBuilderUiEvent

  /** Fetches old and missing prices. Offered in direct mode only, where it costs credits. */
  data object RefreshValue : DeckBuilderUiEvent
  data object OpenDirectModeSettings : DeckBuilderUiEvent

  /** Needs the deck to be there. */
  sealed interface DeckEvent : DeckBuilderUiEvent

  /** @property pickerId the game's picker whose cards are offered; null for every card */
  data class AddCards(val board: String = MAIN_BOARD, val pickerId: String? = null) : DeckEvent
  data class CardClick(val card: Card) : DeckEvent

  data class EditName(val name: String) : DeckEvent
  data class EditDescription(val description: String) : DeckEvent

  data class IncrementCard(val card: Card, val amount: Int = 1) : DeckEvent
  data class DecrementCard(val card: CardKey) : DeckEvent
  data class AddBoosterPack(val packId: String) : DeckEvent
  data object NewBoosterPack : DeckEvent
}
