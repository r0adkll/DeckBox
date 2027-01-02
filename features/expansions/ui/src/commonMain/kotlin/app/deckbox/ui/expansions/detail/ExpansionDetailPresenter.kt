package app.deckbox.ui.expansions.detail

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import app.deckbox.common.compose.widgets.CatalogStatusPresenter
import app.deckbox.common.compose.widgets.OnCatalogUnblocked
import app.deckbox.common.compose.widgets.repeatsOnceUnblocked
import app.deckbox.core.cards.Card
import app.deckbox.core.coroutines.LoadState
import app.deckbox.core.di.UiScope
import app.deckbox.core.logging.bark
import app.deckbox.expansions.catalog.CatalogExpansionRepository
import app.deckbox.expansions.screen.ExpansionDetailScreen
import app.deckbox.features.cards.api.catalog.CardListing
import app.deckbox.features.cards.api.catalog.CatalogCardRepository
import app.deckbox.features.cards.api.catalog.StoredListing
import app.deckbox.features.cards.api.screen.CardDetailPagerScreen
import app.deckbox.features.cards.api.screen.CardDetailPagerScreen.PagedCards
import app.deckbox.features.cards.api.screen.CardDetailScreen
import app.deckbox.features.collection.api.user.UserCollectionRepository
import app.deckbox.features.settings.api.DisplaySettings
import app.deckbox.features.settings.api.screen.SettingsScreen
import app.deckbox.games.api.GameDefinitions
import app.deckbox.network.direct.CreditCosts
import app.deckbox.ui.expansions.listRetryAfter
import app.deckbox.ui.expansions.rememberRetriedLoad
import app.deckbox.ui.expansions.retryByUser
import app.deckbox.ui.filter.sheet.FilterPresenter
import com.slack.circuit.codegen.annotations.CircuitInject
import com.slack.circuit.retained.collectAsRetainedState
import com.slack.circuit.retained.rememberRetained
import com.slack.circuit.runtime.Navigator
import com.slack.circuit.runtime.presenter.Presenter
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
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
  private val catalogStatusPresenter: CatalogStatusPresenter,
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
    val stored = key(listing) {
      remember { observeStored(listing) }.collectAsState(null).value
    }
    val catalog = catalogStatusPresenter.present(
      freshness = stored?.freshness,
      credits = stored?.let(listing::refreshCost) ?: 0,
      totalCount = stored?.totalCount,
    )
    OnCatalogUnblocked(catalog) {
      if (expansion.state == LoadState.Error && catalog.repeatsOnceUnblocked(expansion.failure)) expansion.retry()
    }

    val collected by rememberRetained { collectionRepository.observeCounts() }.collectAsRetainedState(emptyMap())
    val collectedCards by rememberRetained {
      collectionRepository.observeExpansionCounts().map { it[screen.key]?.cards ?: 0 }
    }.collectAsRetainedState(0)

    val cardGridStyle by remember { settings.observeExpansionCardGridStyle() }.collectAsState()

    return ExpansionDetailUiState(
      game = screen.key.game,
      expansion = expansion.state,
      retry = expansionRepository.listRetryAfter(expansion.failure, catalog, screen.key.game, screen.key.language),
      cards = cards,
      catalog = catalog,
      collected = collected,
      collectedCards = collectedCards,
      filterUiState = filterUiState,
      cardGridStyle = cardGridStyle,
    ) { event ->
      when (event) {
        ExpansionDetailUiEvent.NavigateBack -> navigator.pop()
        ExpansionDetailUiEvent.Retry -> expansion.retryByUser(catalog)
        ExpansionDetailUiEvent.OpenDirectModeSettings ->
          navigator.goTo(SettingsScreen(SettingsScreen.Page.Scrydex))
        is ExpansionDetailUiEvent.CardSelected ->
          navigator.goTo(CardDetailPagerScreen(listing.pagerSource(event.card)))
        is ExpansionDetailUiEvent.ChangeGridStyle -> settings.expansionCardGridStyle = event.style
      }
    }
  }

  private fun observeStored(listing: CardListing): Flow<StoredListing?> = cardRepository.observeListing(listing)
    .catch { e ->
      bark(throwable = e) { "Could not read how old the cards of ${screen.key.value} are" }
      emit(null)
    }
}

/**
 * A refresh fetches the stored pages, in either case. The number for an expansion is that of all its pages, so that it
 * does not change as the user scrolls: design 0005, amendment 4, A9.
 */
private fun CardListing.refreshCost(stored: StoredListing): Int = when (this) {
  is CardListing.OfExpansion -> CreditCosts.expansionCards(stored.totalCount)
  is CardListing.Search -> CreditCosts.searchPages(stored.storedPages)
}

/** The pager goes through the same pages as the list, so those already stored are not fetched again. */
private fun CardListing.pagerSource(card: Card): PagedCards = when (this) {
  is CardListing.OfExpansion -> PagedCards.AsExpansion(CardDetailScreen(card), expansion)
  is CardListing.Search -> PagedCards.AsSearch(CardDetailScreen(card), game, language, query)
}
