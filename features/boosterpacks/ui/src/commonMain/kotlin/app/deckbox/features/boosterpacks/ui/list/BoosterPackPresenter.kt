package app.deckbox.features.boosterpacks.ui.list

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import app.deckbox.common.screens.BoosterPackBuilderScreen
import app.deckbox.core.coroutines.LoadState
import app.deckbox.core.coroutines.map
import app.deckbox.core.di.UiScope
import app.deckbox.core.settings.SortOption
import app.deckbox.features.boosterpacks.api.screen.BoosterPackScreen
import app.deckbox.features.boosterpacks.api.user.UserBoosterPackRepository
import app.deckbox.features.boosterpacks.ui.launchWrite
import app.deckbox.features.decks.api.screen.DeckBuilderScreen
import app.deckbox.features.decks.api.user.UserDeckRepository
import app.deckbox.features.settings.api.DisplaySettings
import app.deckbox.features.settings.api.screen.SettingsScreen
import com.slack.circuit.codegen.annotations.CircuitInject
import com.slack.circuit.runtime.Navigator
import com.slack.circuit.runtime.presenter.Presenter
import dev.zacsweers.metro.Inject
import kotlinx.collections.immutable.toImmutableList

@CircuitInject(BoosterPackScreen::class, UiScope::class)
@Inject
class BoosterPackPresenter(
  private val navigator: Navigator,
  private val screen: BoosterPackScreen,
  private val boosterPackRepository: UserBoosterPackRepository,
  private val deckRepository: UserDeckRepository,
  private val settings: DisplaySettings,
) : Presenter<BoosterPackUiState> {

  @Composable
  override fun present(): BoosterPackUiState {
    val coroutineScope = rememberCoroutineScope()

    var attempt by remember { mutableIntStateOf(0) }
    val packs = key(attempt) {
      remember { boosterPackRepository.observeBoosterPacks(screen.game) }.collectAsState(LoadState.Loading).value
    }

    val savedSortOption by remember {
      settings.observeBoosterPackSortOrder()
    }.collectAsState()
    val sortOption = savedSortOption.takeIf { it in BoosterPackSortOptions } ?: SortOption.UpdatedAt

    val sortedPacks = remember(packs, sortOption) {
      packs.map { it.orderedBy(sortOption).toImmutableList() }
    }

    return BoosterPackUiState(
      game = screen.game,
      sortOption = sortOption,
      packs = sortedPacks,
    ) { event ->
      when (event) {
        BoosterPackUiEvent.Retry -> attempt++
        BoosterPackUiEvent.OpenAppSettings -> navigator.goTo(SettingsScreen())
        BoosterPackUiEvent.CreateNew -> navigator.goTo(
          BoosterPackBuilderScreen(boosterPackRepository.createDraft(screen.game)),
        )
        is BoosterPackUiEvent.NewDeck -> coroutineScope.launchWrite {
          val deckId = deckRepository.createDraft(screen.game)
          deckRepository.addBoosterPack(deckId, event.packId)
          navigator.goTo(DeckBuilderScreen(deckId))
        }
        is BoosterPackUiEvent.BoosterPackClick -> navigator.goTo(BoosterPackBuilderScreen(event.packId))
        is BoosterPackUiEvent.Delete -> coroutineScope.launchWrite { boosterPackRepository.delete(event.packId) }
        is BoosterPackUiEvent.Duplicate -> coroutineScope.launchWrite { boosterPackRepository.duplicate(event.packId) }
        is BoosterPackUiEvent.AddToDeck -> coroutineScope.launchWrite {
          deckRepository.addBoosterPack(event.deck.id, event.packId)
        }
        is BoosterPackUiEvent.ChangeSortOption -> settings.boosterPackSortOrder = event.sortOption
      }
    }
  }
}
