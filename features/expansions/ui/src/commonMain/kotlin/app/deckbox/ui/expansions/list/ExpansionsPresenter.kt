package app.deckbox.ui.expansions.list

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import app.deckbox.common.compose.widgets.CatalogStatusPresenter
import app.deckbox.common.compose.widgets.LanguageScope
import app.deckbox.common.compose.widgets.OnCatalogUnblocked
import app.deckbox.common.compose.widgets.repeatsOnceUnblocked
import app.deckbox.core.cards.Expansion
import app.deckbox.core.catalog.Stored
import app.deckbox.core.coroutines.LoadState
import app.deckbox.core.di.UiScope
import app.deckbox.core.logging.bark
import app.deckbox.expansions.catalog.CatalogExpansionRepository
import app.deckbox.expansions.screen.ExpansionDetailScreen
import app.deckbox.expansions.screen.ExpansionsScreen
import app.deckbox.features.cards.api.screen.FavoritesScreen
import app.deckbox.features.cards.api.user.FavoriteRepository
import app.deckbox.features.collection.api.user.UserCollectionRepository
import app.deckbox.features.settings.api.DisplaySettings
import app.deckbox.features.settings.api.GameSettings
import app.deckbox.features.settings.api.screen.SettingsScreen
import app.deckbox.games.api.ExpansionGroup
import app.deckbox.games.api.GameDefinitions
import app.deckbox.network.direct.CreditCosts
import app.deckbox.ui.expansions.listRetryAfter
import app.deckbox.ui.expansions.rememberRetriedLoad
import app.deckbox.ui.expansions.retryByUser
import com.slack.circuit.codegen.annotations.CircuitInject
import com.slack.circuit.retained.collectAsRetainedState
import com.slack.circuit.retained.rememberRetained
import com.slack.circuit.runtime.Navigator
import com.slack.circuit.runtime.presenter.Presenter
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

@Inject
@CircuitInject(ExpansionsScreen::class, UiScope::class)
class ExpansionsPresenter(
  private val navigator: Navigator,
  private val screen: ExpansionsScreen,
  private val expansionRepository: CatalogExpansionRepository,
  private val favoriteRepository: FavoriteRepository,
  private val collectionRepository: UserCollectionRepository,
  private val displaySettings: DisplaySettings,
  private val gameSettings: GameSettings,
  private val catalogStatusPresenter: CatalogStatusPresenter,
  games: GameDefinitions,
) : Presenter<ExpansionsUiState> {

  private val definition = games[screen.game]

  @Composable
  override fun present(): ExpansionsUiState {
    val language by remember { gameSettings.observeSearchLanguage(screen.game) }.collectAsState()
    val languages by remember { gameSettings.observeEnabledLanguages(screen.game) }.collectAsState()
    val expansions = rememberRetriedLoad(language) {
      expansionRepository.observeExpansions(screen.game, language)
    }

    val stored = expansions.state.dataOrNull
    val catalog = catalogStatusPresenter.present(
      freshness = stored?.freshness,
      credits = CreditCosts.expansionList(stored?.value?.size ?: 0),
    )
    OnCatalogUnblocked(catalog) {
      if (expansions.state == LoadState.Error && catalog.repeatsOnceUnblocked(expansions.failure)) expansions.retry()
    }
    var isRefreshing by remember(language) { mutableStateOf(false) }
    var refreshFailure by remember(language) { mutableStateOf<Throwable?>(null) }
    val coroutineScope = rememberCoroutineScope()

    var searchQuery by rememberSaveable { mutableStateOf<String?>(null) }
    val groups = remember(expansions.state, searchQuery) { expansions.state.grouped(searchQuery) }

    val collectedCards by rememberRetained {
      collectionRepository.observeExpansionCounts().map { counts -> counts.mapValues { it.value.cards } }
    }.collectAsRetainedState(emptyMap())

    val expansionCardStyle by remember { displaySettings.observeExpansionCardStyle() }.collectAsState()

    val hasFavorites by rememberRetained {
      favoriteRepository.observeFavoriteKeys().map { keys -> keys.any { it.game == screen.game } }
    }.collectAsRetainedState(false)

    return ExpansionsUiState(
      game = screen.game,
      languageScope = LanguageScope.of(languages, selected = language),
      groups = groups,
      retry = expansionRepository.listRetryAfter(expansions.failure, catalog, screen.game, language),
      catalog = catalog.copy(
        offer = catalog.offer?.copy(isRefreshing = isRefreshing, hasFailed = refreshFailure != null),
      ),
      collectedCards = collectedCards,
      expansionCardStyle = expansionCardStyle,
      query = searchQuery,
      hasFavorites = hasFavorites,
    ) { event ->
      when (event) {
        ExpansionsUiEvent.Retry -> expansions.retryByUser(catalog)
        ExpansionsUiEvent.Refresh -> if (!isRefreshing) {
          isRefreshing = true
          refreshFailure?.let(catalog.forget)
          coroutineScope.launch {
            // What is stored stays, with its date and the offer
            val result = expansionRepository.refreshExpansions(screen.game, language)
              .onFailure { bark(throwable = it) { "Could not refresh the expansions" } }
            refreshFailure = result.exceptionOrNull()
            isRefreshing = false
          }
        }
        ExpansionsUiEvent.OpenDirectModeSettings -> navigator.goTo(SettingsScreen(SettingsScreen.Page.Scrydex))
        is ExpansionsUiEvent.ChangeCardStyle -> displaySettings.expansionCardStyle = event.style
        is ExpansionsUiEvent.ExpansionClicked -> navigator.goTo(ExpansionDetailScreen(event.expansion.key))
        is ExpansionsUiEvent.SearchUpdated -> searchQuery = event.query
        ExpansionsUiEvent.SearchCleared -> searchQuery = null
        is ExpansionsUiEvent.LanguageChanged -> gameSettings.setSearchLanguage(screen.game, event.language)
        ExpansionsUiEvent.FavoritesClick -> navigator.goTo(FavoritesScreen(screen.game))
      }
    }
  }

  private fun LoadState<out Stored<List<Expansion>>>.grouped(query: String?): LoadState<out List<ExpansionGroup>> =
    when (this) {
      is LoadState.Loaded -> LoadState.Loaded(
        definition
          ?.groupExpansions(if (query.isNullOrBlank()) data.value else data.value.filter { it.matches(query) })
          .orEmpty(),
      )
      LoadState.Loading -> LoadState.Loading
      LoadState.Error -> LoadState.Error
    }
}

private fun Expansion.matches(query: String): Boolean =
  listOfNotNull(name, nameEn, series, code).any { it.contains(query, ignoreCase = true) }
