package app.deckbox.ui.expansions.list

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import app.deckbox.common.compose.widgets.LanguageScope
import app.deckbox.core.cards.Expansion
import app.deckbox.core.coroutines.LoadState
import app.deckbox.core.di.UiScope
import app.deckbox.expansions.catalog.CatalogExpansionRepository
import app.deckbox.expansions.screen.ExpansionDetailScreen
import app.deckbox.expansions.screen.ExpansionsScreen
import app.deckbox.features.cards.api.screen.FavoritesScreen
import app.deckbox.features.cards.api.user.FavoriteRepository
import app.deckbox.features.collection.api.user.UserCollectionRepository
import app.deckbox.features.settings.api.DisplaySettings
import app.deckbox.features.settings.api.GameSettings
import app.deckbox.games.api.ExpansionGroup
import app.deckbox.games.api.GameDefinitions
import app.deckbox.ui.expansions.rememberRetriedLoad
import com.slack.circuit.codegen.annotations.CircuitInject
import com.slack.circuit.retained.collectAsRetainedState
import com.slack.circuit.retained.rememberRetained
import com.slack.circuit.runtime.Navigator
import com.slack.circuit.runtime.presenter.Presenter
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.flow.map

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
  games: GameDefinitions,
) : Presenter<ExpansionsUiState> {

  private val definition = games[screen.game]

  @Composable
  override fun present(): ExpansionsUiState {
    val language by remember { gameSettings.observeSearchLanguage(screen.game) }.collectAsState()
    val languages by remember { gameSettings.observeEnabledLanguages(screen.game) }.collectAsState()
    val expansions = rememberRetriedLoad(language) {
      expansionRepository.observeExpansions(screen.game, language).map { it.value }
    }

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
      collectedCards = collectedCards,
      expansionCardStyle = expansionCardStyle,
      query = searchQuery,
      hasFavorites = hasFavorites,
    ) { event ->
      when (event) {
        ExpansionsUiEvent.Retry -> expansions.retry()
        is ExpansionsUiEvent.ChangeCardStyle -> displaySettings.expansionCardStyle = event.style
        is ExpansionsUiEvent.ExpansionClicked -> navigator.goTo(ExpansionDetailScreen(event.expansion.key))
        is ExpansionsUiEvent.SearchUpdated -> searchQuery = event.query
        ExpansionsUiEvent.SearchCleared -> searchQuery = null
        is ExpansionsUiEvent.LanguageChanged -> gameSettings.setSearchLanguage(screen.game, event.language)
        ExpansionsUiEvent.FavoritesClick -> navigator.goTo(FavoritesScreen(screen.game))
      }
    }
  }

  private fun LoadState<out List<Expansion>>.grouped(query: String?): LoadState<out List<ExpansionGroup>> =
    when (this) {
      is LoadState.Loaded -> LoadState.Loaded(
        definition?.groupExpansions(if (query.isNullOrBlank()) data else data.filter { it.matches(query) }).orEmpty(),
      )
      LoadState.Loading -> LoadState.Loading
      LoadState.Error -> LoadState.Error
    }
}

private fun Expansion.matches(query: String): Boolean =
  listOfNotNull(name, nameEn, series, code).any { it.contains(query, ignoreCase = true) }
