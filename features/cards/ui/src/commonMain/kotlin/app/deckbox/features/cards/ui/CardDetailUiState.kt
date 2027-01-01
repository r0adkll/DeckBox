package app.deckbox.features.cards.ui

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.paging.PagingData
import app.deckbox.common.compose.message.UiMessage
import app.deckbox.common.compose.widgets.CatalogStatus
import app.deckbox.common.screens.BoosterPackPickerScreen
import app.deckbox.core.cards.Card
import app.deckbox.core.cards.CardTextMode
import app.deckbox.core.coroutines.LoadState
import app.deckbox.core.games.Game
import app.deckbox.features.decks.api.screen.DeckPickerScreen
import app.deckbox.games.api.Label
import app.deckbox.ui.pricing.PriceCardState
import com.slack.circuit.runtime.CircuitUiEvent
import com.slack.circuit.runtime.CircuitUiState
import kotlinx.coroutines.flow.Flow

/**
 * @property cardName as printed, in [language]
 * @property textMode which text a card that is not in English shows
 * @property canSwitchText whether the card has a translation of at least one text. It does not depend on the languages
 * that are switched on: the user can have the card in a deck
 * @property isUntranslated whether the card is not in English and has no translation at all
 * @property prices of one variant at a time. Empty of variants until the card has loaded
 * @property catalog why nothing can be fetched, which matters only for what is not stored
 * @property deckState null when the card was not opened from a deck or booster pack
 * @property collection the variants of the card, and those the user owns that it no longer has
 * @property related empty until the card has loaded. A row that is not stored is left out in direct mode
 * and while nothing can be fetched
 */
@Stable
data class CardDetailUiState(
  val game: Game,
  val cardName: String,
  val language: String,
  val cardImageUrl: String?,
  val card: LoadState<out Card>,
  val textMode: CardTextMode,
  val canSwitchText: Boolean,
  val isUntranslated: Boolean,
  val prices: PriceCardState,
  val catalog: CatalogStatus = CatalogStatus(),
  val deckState: DeckState?,
  val collection: List<VariantCount>,
  val isFavorite: Boolean,
  val related: List<RelatedRow>,
  val uiMessage: UiMessage? = null,
  val eventSink: (CardDetailUiEvent) -> Unit,
) : CircuitUiState

@Stable
data class DeckState(
  val count: Int,
)

/**
 * How many copies of a variant the user owns.
 *
 * @property name the upstream variant name
 * @property count every copy, whatever its condition or grade
 * @property plainCount the copies with no condition and no grade, which are the only ones this screen removes
 * @property isOffered whether copies can be added. False for a variant that the card no longer has
 */
@Immutable
data class VariantCount(
  val name: String,
  val count: Int,
  val plainCount: Int,
  val isOffered: Boolean,
)

/**
 * A row of related cards, which the card's game decides.
 *
 * @property label resolved by the game's `GameUi`
 * @property cards the same instance for as long as the screen is on the back stack and, if it is only what is stored,
 * that does not change
 */
@Stable
data class RelatedRow(
  val label: Label,
  val cards: Flow<PagingData<Card>>,
)

/** An event that adds the card does nothing until the card has loaded, because its snapshot is stored with it. */
sealed interface CardDetailUiEvent : CircuitUiEvent {
  data object NavigateBack : CardDetailUiEvent

  /** Opens the expansion of the card. */
  data object OpenExpansion : CardDetailUiEvent
  data object NewBoosterPack : CardDetailUiEvent
  data object NewDeck : CardDetailUiEvent

  data class ClearUiMessage(val id: Long) : CardDetailUiEvent
  data class SwitchText(val mode: CardTextMode) : CardDetailUiEvent

  /** Shows the prices of the variant called [name]. */
  data class SelectVariant(val name: String) : CardDetailUiEvent

  /** Fetches the card and its prices again, after that failed. */
  data object RetryPrices : CardDetailUiEvent

  /** Fetches prices that are stored again. Offered in direct mode only, where it costs credits. */
  data object RefreshPrices : CardDetailUiEvent
  data object OpenDirectModeSettings : CardDetailUiEvent

  data class Favorite(val value: Boolean) : CardDetailUiEvent
  data class CardClick(val card: Card) : CardDetailUiEvent
  data class AddToDeck(val deck: DeckPickerScreen.Response.Deck) : CardDetailUiEvent
  data class AddToBoosterPack(val boosterPack: BoosterPackPickerScreen.Response.Pack) : CardDetailUiEvent

  data object IncrementCount : CardDetailUiEvent
  data object DecrementCount : CardDetailUiEvent
  data class IncrementCollectionCount(val variant: String) : CardDetailUiEvent
  data class DecrementCollectionCount(val variant: String) : CardDetailUiEvent
}
