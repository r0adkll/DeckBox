package app.deckbox.features.cards.ui

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.paging.PagingData
import app.deckbox.backend.contract.search.CardQuery
import app.deckbox.common.compose.message.UiMessage
import app.deckbox.common.compose.widgets.CatalogNotice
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
 * @property related empty until the card has loaded. In direct mode a row that is not stored offers to load it. While
 * nothing can be fetched it is left out
 * @property relatedBlocked why the rows that are left out cannot be loaded, in direct mode. Null if the price card
 * says it already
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
  val relatedBlocked: CatalogNotice.Blocked? = null,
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
 * @property query what the row searches for. Rows of one card can share a label, and not this
 */
@Stable
sealed interface RelatedRow {
  val label: Label
  val query: CardQuery

  /**
   * @property cards the same instance for as long as the screen is on the back stack and, if it is only what is stored,
   * that does not change
   */
  data class Cards(
    override val label: Label,
    override val query: CardQuery,
    val cards: Flow<PagingData<Card>>,
  ) : RelatedRow

  /**
   * A row that is not stored, in direct mode, where loading it costs credits and so waits for a tap.
   *
   * @property subject the name that the row searches for, to tell the buttons of two rows apart
   * @property language of [subject]
   * @property credits what loading it costs
   * @property isLoading whether the search is running, which is shown in place of the button
   * @property hasFailed whether the last search that the user asked for failed
   */
  data class NotLoaded(
    override val label: Label,
    override val query: CardQuery,
    val subject: String?,
    val language: String,
    val credits: Int,
    val isLoading: Boolean = false,
    val hasFailed: Boolean = false,
  ) : RelatedRow
}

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

  /** Searches for a row of related cards that is not stored. Offered in direct mode only, where it costs credits. */
  data class LoadRelated(val query: CardQuery) : CardDetailUiEvent

  data class Favorite(val value: Boolean) : CardDetailUiEvent
  data class CardClick(val card: Card) : CardDetailUiEvent
  data class AddToDeck(val deck: DeckPickerScreen.Response.Deck) : CardDetailUiEvent
  data class AddToBoosterPack(val boosterPack: BoosterPackPickerScreen.Response.Pack) : CardDetailUiEvent

  data object IncrementCount : CardDetailUiEvent
  data object DecrementCount : CardDetailUiEvent
  data class IncrementCollectionCount(val variant: String) : CardDetailUiEvent
  data class DecrementCollectionCount(val variant: String) : CardDetailUiEvent
}
