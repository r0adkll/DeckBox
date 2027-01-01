package app.deckbox.features.cards.ui.pager

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import app.deckbox.common.compose.widgets.CatalogStatusPresenter
import app.deckbox.common.compose.widgets.OnCatalogUnblocked
import app.deckbox.core.cards.Card
import app.deckbox.core.cards.CardKey
import app.deckbox.core.cards.Stacked
import app.deckbox.core.di.UiScope
import app.deckbox.core.logging.LogPriority
import app.deckbox.core.logging.bark
import app.deckbox.features.boosterpacks.api.user.UserBoosterPackRepository
import app.deckbox.features.cards.api.catalog.CardListing
import app.deckbox.features.cards.api.catalog.CatalogCardRepository
import app.deckbox.features.cards.api.screen.CardDetailPagerScreen
import app.deckbox.features.cards.api.screen.CardDetailPagerScreen.PagedCards
import app.deckbox.features.cards.api.screen.CardDetailScreen
import app.deckbox.features.cards.api.user.FavoriteRepository
import app.deckbox.features.decks.api.user.UserDeckRepository
import app.deckbox.features.decks.api.user.UserDeckRepository.Companion.MAIN_BOARD
import app.deckbox.games.api.GameDefinitions
import com.slack.circuit.codegen.annotations.CircuitInject
import com.slack.circuit.retained.collectAsRetainedState
import com.slack.circuit.retained.rememberRetained
import com.slack.circuit.runtime.Navigator
import com.slack.circuit.runtime.presenter.Presenter
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.take

/** How many pages before the last one the next cards of a listing are fetched. */
private const val PREFETCH_DISTANCE = 3

/**
 * The cards of an expansion or a search are those already stored, and more are fetched only as the user gets to the
 * end of them. So opening the pager from a list costs nothing in direct mode. The user's own cards make no request.
 */
@CircuitInject(CardDetailPagerScreen::class, UiScope::class)
@Inject
class CardDetailPagerPresenter(
  private val navigator: Navigator,
  private val screen: CardDetailPagerScreen,
  private val catalogCardRepository: CatalogCardRepository,
  private val favoriteRepository: FavoriteRepository,
  private val deckRepository: UserDeckRepository,
  private val boosterPackRepository: UserBoosterPackRepository,
  private val gameDefinitions: GameDefinitions,
  private val catalogStatusPresenter: CatalogStatusPresenter,
) : Presenter<CardDetailPagerUiState> {

  private val initialCard = screen.pagedCards.initialCard

  @Composable
  override fun present(): CardDetailPagerUiState {
    val pages by rememberRetained { observePages() }.collectAsRetainedState(null)
    var shownPage by rememberRetained { mutableStateOf<Int?>(null) }

    FetchNextCards(pages, shownPage)

    return CardDetailPagerUiState(
      navigator = navigator,
      detailPage = CardDetailPage(
        initialScreen = initialCard,
        screens = pages?.screens ?: listOf(initialCard),
      ),
    ) { event ->
      when (event) {
        CardDetailPagerUiEvent.NavigateBack -> navigator.pop()
        is CardDetailPagerUiEvent.PageShown -> shownPage = event.page
      }
    }
  }

  /**
   * A request that fails is made again when the user comes back to the end. One that the catalog's state did not allow
   * waits for the user to change that, or to swipe on.
   */
  @Composable
  private fun FetchNextCards(pages: Pages?, shownPage: Int?) {
    val listing = screen.pagedCards.listing ?: return
    val isNearEnd = pages != null && shownPage != null && shownPage >= pages.screens.size - PREFETCH_DISTANCE
    val catalog = catalogStatusPresenter.present()
    val isBlocked = catalog.blocked != null
    var attempt by remember { mutableIntStateOf(0) }
    var isWaiting by rememberRetained { mutableStateOf(false) }
    OnCatalogUnblocked(catalog) { attempt++ }
    LaunchedEffect(isNearEnd, attempt, pages?.lastCard) {
      isWaiting = isNearEnd && isBlocked
      if (isNearEnd && !isBlocked) {
        catalogCardRepository.fetchNextPage(listing, after = pages.lastCard).onFailure { e ->
          bark(LogPriority.WARN, throwable = e) { "Could not fetch more cards for the pager" }
        }
      }
    }
    // After the other, which has already fetched if this page is what brought the user near the end
    LaunchedEffect(shownPage) {
      if (isWaiting && !isBlocked) attempt++
    }
  }

  /** What the user owns is read once: a card that is removed from its own page should not take the page away. */
  private fun observePages(): Flow<Pages> = when (val source = screen.pagedCards) {
    is PagedCards.AsExpansion, is PagedCards.AsSearch ->
      catalogCardRepository.observeListedCards(checkNotNull(source.listing)).map { it.orEmpty() }
    is PagedCards.AsFavorites -> favoriteRepository.observeFavorites(source.game).take(1)
    is PagedCards.AsDeck -> deckRepository.observeContents(source.deckId).take(1)
      // The only board that the builder draws
      .map { it?.cards?.get(MAIN_BOARD).orEmpty().inBuilderOrder() }
    is PagedCards.AsBoosterPack -> boosterPackRepository.observeCards(source.packId).take(1)
      .map { it.inBuilderOrder() }
  }
    .toPages()
    .catch { e ->
      // Keep showing the initial card
      bark(throwable = e) { "Error loading the cards of the pager" }
    }

  /**
   * The initial card comes first if the cards lack it, and then stays there, so that its page does not move when a
   * later part of a listing turns out to have it. While there are no cards it is the only page, and can still move.
   */
  private fun Flow<List<Card>>.toPages(): Flow<Pages> = flow {
    var isInitialCardAdded = false
    collect { cards ->
      val screens = cards.map {
        CardDetailScreen(it, initialCard.deckId, initialCard.packId, isSwipedTo = it.key != initialCard.key)
      }.distinctBy { it.key }
      if (screens.isNotEmpty() && screens.none { it.key == initialCard.key }) isInitialCardAdded = true
      emit(
        Pages(
          screens = if (isInitialCardAdded || screens.isEmpty()) {
            listOf(initialCard) + screens.filter { it.key != initialCard.key }
          } else {
            screens
          },
          lastCard = cards.lastOrNull()?.key,
        ),
      )
    }
  }

  /** The order of the sections in the builder, if this build has the game. */
  private fun List<Stacked<Card>>.inBuilderOrder(): List<Card> {
    val definition = firstOrNull()?.let { gameDefinitions[it.card.game] }
    val board = definition?.boards?.find { it.id == MAIN_BOARD }
    val stacks = if (definition != null && board != null) {
      definition.sections(board, this).flatMap { section -> section.items.flatMap { it.cards } }
    } else {
      this
    }
    return stacks.map { it.card }
  }

  /** @property lastCard the last card of the source, wherever its page is */
  private data class Pages(val screens: List<CardDetailScreen>, val lastCard: CardKey?)
}

/** What the cards are fetched from, or null for the user's own. */
private val PagedCards.listing: CardListing?
  get() = when (this) {
    is PagedCards.AsExpansion -> CardListing.OfExpansion(expansionKey)
    is PagedCards.AsSearch -> CardListing.Search(game, language, query)
    is PagedCards.AsBoosterPack, is PagedCards.AsDeck, is PagedCards.AsFavorites -> null
  }
