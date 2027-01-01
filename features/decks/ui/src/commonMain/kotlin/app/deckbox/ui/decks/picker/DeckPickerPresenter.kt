package app.deckbox.ui.decks.picker

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import app.deckbox.common.compose.overlays.overlayResult
import app.deckbox.core.coroutines.LoadState
import app.deckbox.core.di.UiScope
import app.deckbox.core.model.Deck
import app.deckbox.features.decks.api.DeckRepository
import app.deckbox.features.decks.api.screen.DeckPickerScreen
import app.deckbox.features.decks.api.screen.DeckPickerScreen.Response
import com.slack.circuit.codegen.annotations.CircuitInject
import com.slack.circuit.runtime.Navigator
import com.slack.circuit.runtime.presenter.Presenter
import dev.zacsweers.metro.Inject
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

@CircuitInject(DeckPickerScreen::class, UiScope::class)
@Inject
class DeckPickerPresenter(
  private val navigator: Navigator,
  private val deckRepository: DeckRepository,
) : Presenter<DeckPickerUiState> {

  @Composable
  override fun present(): DeckPickerUiState {
    val decksLoadState by remember {
      deckRepository.observeDecks()
        .map<List<Deck>, LoadState<ImmutableList<Deck>>> { LoadState.Loaded(it.toImmutableList()) }
        .catch {
          @Suppress("UNCHECKED_CAST")
          emit(LoadState.Error as LoadState<ImmutableList<Deck>>)
        }
    }.collectAsState(LoadState.Loading)

    return DeckPickerUiState(
      isLoading = decksLoadState is LoadState.Loading,
      decks = decksLoadState.dataOrNull ?: persistentListOf(),
    ) { event ->
      when (event) {
        DeckPickerUiEvent.Close -> navigator.pop()
        DeckPickerUiEvent.NewDeck -> navigator.overlayResult(Response.NewDeck)
        is DeckPickerUiEvent.DeckPicked -> navigator.overlayResult(Response.Deck(event.deck.id, event.deck.name))
      }
    }
  }
}
