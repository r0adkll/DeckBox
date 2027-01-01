package app.deckbox.ui.expansions.detail

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import app.deckbox.core.cards.Card
import app.deckbox.core.di.UiScope
import app.deckbox.expansions.catalog.CatalogExpansionRepository
import app.deckbox.expansions.screen.ExpansionDetailScreen
import app.deckbox.features.cards.api.catalog.CardListing
import app.deckbox.features.cards.api.catalog.CatalogCardRepository
import app.deckbox.features.cards.api.screen.CardDetailPagerScreen
import app.deckbox.features.cards.api.screen.CardDetailPagerScreen.PagedCards
import app.deckbox.features.cards.api.screen.CardDetailScreen
import app.deckbox.features.collection.api.user.UserCollectionRepository
import app.deckbox.features.settings.api.DisplaySettings
import app.deckbox.games.api.GameDefinitions
import app.deckbox.ui.expansions.rememberRetriedLoad
import app.deckbox.ui.filter.sheet.FilterPresenter
import com.slack.circuit.codegen.annotations.CircuitInject
import com.slack.circuit.retained.collectAsRetainedState
import com.slack.circuit.retained.rememberRetained
import com.slack.circuit.runtime.Navigator
import com.slack.circuit.runtime.presenter.Presenter
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.flow.map

@CircuitInject(ExpansionDetailScreen::class, UiScope::class)
@Inject
class ExpansionDetailPresenter(
  private val navigator: Navigator,
  private val screen: ExpansionDetailScreen,
  private val expansionRepository: CatalogExpansionRepository,
  private val cardRepository: CatalogCardRepository,
  private val collectionRepository: UserCollectionRepository,
  private val filterPresenter: FilterPresenter,
  private val settings: DisplaySettings,
  games: GameDefinitions,
) : Presenter<ExpansionDetailUiState> {

  private val filterPresentation = games[screen.key.game]?.filterPresentation.orEmpty()
  private val filter = ExpansionFilter.of(screen.key, filterPresentation)

  @Composable
  override fun present(): ExpansionDetailUiState {
    val expansion = rememberRetriedLoad(screen.key) {
      expansionRepository.observeExpansion(screen.key).map { it.value }
    }

    val filterUiState = filter?.let {
      filterPresenter.present(
        schema = it.schema,
        presentation = filterPresentation,
        language = screen.key.language,
        // The expansion is fixed
        expansions = emptyList(),
      )
    }

    val listing = if (filter != null && filterUiState != null) {
      filter.listing(filterUiState.applied)
    } else {
      CardListing.OfExpansion(screen.key)
    }
    // Another instance would make the request again. See `rememberRetainedPagingItems`
    val cards = rememberRetained(listing) { cardRepository.pageCards(listing) }

    val collected by rememberRetained { collectionRepository.observeCounts() }.collectAsRetainedState(emptyMap())
    val collectedCards by rememberRetained {
      collectionRepository.observeExpansionCounts().map { it[screen.key]?.cards ?: 0 }
    }.collectAsRetainedState(0)

    val cardGridStyle by remember { settings.observeExpansionCardGridStyle() }.collectAsState()

    return ExpansionDetailUiState(
      game = screen.key.game,
      expansion = expansion.state,
      cards = cards,
      collected = collected,
      collectedCards = collectedCards,
      filterUiState = filterUiState,
      cardGridStyle = cardGridStyle,
    ) { event ->
      when (event) {
        ExpansionDetailUiEvent.NavigateBack -> navigator.pop()
        ExpansionDetailUiEvent.Retry -> expansion.retry()
        is ExpansionDetailUiEvent.CardSelected ->
          navigator.goTo(CardDetailPagerScreen(listing.pagerSource(event.card)))
        is ExpansionDetailUiEvent.ChangeGridStyle -> settings.expansionCardGridStyle = event.style
      }
    }
  }
}

/** The pager goes through the same pages as the list, so those already stored are not fetched again. */
private fun CardListing.pagerSource(card: Card): PagedCards = when (this) {
  is CardListing.OfExpansion -> PagedCards.AsExpansion(CardDetailScreen(card), expansion)
  is CardListing.Search -> PagedCards.AsSearch(CardDetailScreen(card), game, language, query)
}
