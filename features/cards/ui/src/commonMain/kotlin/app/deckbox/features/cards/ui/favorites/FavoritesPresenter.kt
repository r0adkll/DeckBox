package app.deckbox.features.cards.ui.favorites

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import app.deckbox.core.cards.Card
import app.deckbox.core.coroutines.LoadState
import app.deckbox.core.di.UiScope
import app.deckbox.core.logging.bark
import app.deckbox.features.cards.api.screen.CardDetailPagerScreen
import app.deckbox.features.cards.api.screen.CardDetailPagerScreen.PagedCards
import app.deckbox.features.cards.api.screen.CardDetailScreen
import app.deckbox.features.cards.api.screen.FavoritesScreen
import app.deckbox.features.cards.api.user.FavoriteRepository
import app.deckbox.features.collection.api.user.UserCollectionRepository
import app.deckbox.features.settings.api.DisplaySettings
import com.slack.circuit.codegen.annotations.CircuitInject
import com.slack.circuit.retained.collectAsRetainedState
import com.slack.circuit.retained.rememberRetained
import com.slack.circuit.runtime.Navigator
import com.slack.circuit.runtime.presenter.Presenter
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

/** Reads the user database alone, so it works without the catalog and makes no request. */
@CircuitInject(FavoritesScreen::class, UiScope::class)
@Inject
class FavoritesPresenter(
  private val navigator: Navigator,
  private val screen: FavoritesScreen,
  private val favoriteRepository: FavoriteRepository,
  private val collectionRepository: UserCollectionRepository,
  private val settings: DisplaySettings,
) : Presenter<FavoritesUiState> {

  @Composable
  override fun present(): FavoritesUiState {
    val cards by rememberRetained { observeCards() }.collectAsRetainedState(LoadState.Loading)
    val collected by rememberRetained { collectionRepository.observeCounts() }.collectAsRetainedState(emptyMap())
    val cardGridStyle by remember { settings.observeExpansionCardGridStyle() }.collectAsState()

    return FavoritesUiState(
      cards = cards,
      collected = collected,
      cardGridStyle = cardGridStyle,
    ) { event ->
      when (event) {
        FavoritesUiEvent.NavigateBack -> navigator.pop()
        is FavoritesUiEvent.CardClick -> navigator.goTo(
          CardDetailPagerScreen(PagedCards.AsFavorites(CardDetailScreen(event.card), screen.game)),
        )
      }
    }
  }

  private fun observeCards(): Flow<LoadState<out List<Card>>> = favoriteRepository.observeFavorites(screen.game)
    .map<List<Card>, LoadState<out List<Card>>> { LoadState.Loaded(it) }
    .catch { e ->
      bark(throwable = e) { "Could not read the favorites" }
      emit(LoadState.Error)
    }
}
