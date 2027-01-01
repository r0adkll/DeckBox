package app.deckbox.features.boosterpacks.ui.builder

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import app.deckbox.common.screens.BoosterPackBuilderScreen
import app.deckbox.common.screens.BrowseScreen
import app.deckbox.core.cards.Card
import app.deckbox.core.cards.Stacked
import app.deckbox.core.cards.stack
import app.deckbox.core.coroutines.DispatcherProvider
import app.deckbox.core.coroutines.LoadState
import app.deckbox.core.decks.BoosterPack
import app.deckbox.core.decks.DeckContents
import app.deckbox.core.di.UiScope
import app.deckbox.core.logging.LogPriority
import app.deckbox.core.logging.bark
import app.deckbox.features.boosterpacks.api.user.UserBoosterPackRepository
import app.deckbox.features.boosterpacks.ui.builder.BoosterPackBuilderUiEvent.AddCards
import app.deckbox.features.boosterpacks.ui.builder.BoosterPackBuilderUiEvent.AddToDeck
import app.deckbox.features.boosterpacks.ui.builder.BoosterPackBuilderUiEvent.CardClick
import app.deckbox.features.boosterpacks.ui.builder.BoosterPackBuilderUiEvent.DecrementCard
import app.deckbox.features.boosterpacks.ui.builder.BoosterPackBuilderUiEvent.EditName
import app.deckbox.features.boosterpacks.ui.builder.BoosterPackBuilderUiEvent.IncrementCard
import app.deckbox.features.boosterpacks.ui.builder.BoosterPackBuilderUiEvent.NavigateBack
import app.deckbox.features.boosterpacks.ui.builder.BoosterPackBuilderUiEvent.NewDeck
import app.deckbox.features.boosterpacks.ui.builder.BoosterPackBuilderUiEvent.OpenDirectModeSettings
import app.deckbox.features.boosterpacks.ui.builder.BoosterPackBuilderUiEvent.RefreshValue
import app.deckbox.features.boosterpacks.ui.builder.BoosterPackBuilderUiEvent.RetryPack
import app.deckbox.features.boosterpacks.ui.builder.BoosterPackBuilderUiEvent.RetryValue
import app.deckbox.features.boosterpacks.ui.launchWrite
import app.deckbox.features.cards.api.screen.CardDetailPagerScreen
import app.deckbox.features.cards.api.screen.CardDetailPagerScreen.PagedCards
import app.deckbox.features.cards.api.screen.CardDetailScreen
import app.deckbox.features.decks.api.screen.DeckBuilderScreen
import app.deckbox.features.decks.api.user.UserDeckRepository
import app.deckbox.features.settings.api.screen.SettingsScreen
import app.deckbox.games.api.GameDefinitions
import app.deckbox.ui.pricing.ValuePresenter
import app.deckbox.ui.pricing.ValuedCards
import com.slack.circuit.codegen.annotations.CircuitInject
import com.slack.circuit.runtime.Navigator
import com.slack.circuit.runtime.presenter.Presenter
import dev.zacsweers.metro.Inject
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn

@CircuitInject(BoosterPackBuilderScreen::class, UiScope::class)
@Inject
class BoosterPackBuilderPresenter(
  private val navigator: Navigator,
  private val screen: BoosterPackBuilderScreen,
  private val repository: UserBoosterPackRepository,
  private val deckRepository: UserDeckRepository,
  private val games: GameDefinitions,
  private val dispatcherProvider: DispatcherProvider,
  private val valuePresenter: ValuePresenter,
) : Presenter<BoosterPackBuilderUiState> {

  private val valuedCards = object : ValuedCards {
    override fun observeValue() = repository.observeValue(screen.id)
    override fun observePriceRefresh() = repository.observePriceRefresh(screen.id)
    override suspend fun refreshPrices() = repository.refreshPrices(screen.id)
  }

  @Composable
  override fun present(): BoosterPackBuilderUiState {
    val coroutineScope = rememberCoroutineScope()

    var attempt by remember { mutableIntStateOf(0) }
    val packState = key(attempt) { remember { observePack() }.collectAsState(LoadState.Loading).value }
    val pack = packState.dataOrNull

    val value = valuePresenter.present(valuedCards)

    return BoosterPackBuilderUiState(packState, value.state, value.catalog) { event ->
      when (event) {
        NavigateBack -> navigator.pop()
        RetryPack -> attempt++
        NewDeck -> if (pack != null) {
          coroutineScope.launchWrite {
            val deckId = deckRepository.createDraft(pack.boosterPack.game)
            deckRepository.addBoosterPack(deckId, screen.id)
            navigator.goTo(DeckBuilderScreen(deckId))
          }
        }
        AddCards -> if (pack != null) {
          navigator.goTo(BrowseScreen(pack.boosterPack.game, packId = screen.id))
        }
        is CardClick -> navigator.goTo(pagerAt(event.card))
        is EditName -> coroutineScope.launchWrite { repository.rename(screen.id, event.name) }
        is IncrementCard -> coroutineScope.launchWrite { repository.addCards(screen.id, listOf(event.card.stack())) }
        is DecrementCard -> coroutineScope.launchWrite { repository.removeCopies(screen.id, event.card) }
        is AddToDeck -> coroutineScope.launchWrite { deckRepository.addBoosterPack(event.deck.id, screen.id) }
        RetryValue, RefreshValue -> value.onRefresh()
        OpenDirectModeSettings -> navigator.goTo(SettingsScreen(SettingsScreen.Page.Scrydex))
      }
    }
  }

  private fun observePack(): Flow<LoadState<out LoadedBoosterPack>> = combine(
    repository.observeBoosterPack(screen.id),
    repository.observeCards(screen.id),
  ) { pack, cards ->
    if (pack == null) {
      bark("BoosterPackBuilder", LogPriority.WARN) { "There is no booster pack ${screen.id}" }
      LoadState.Error
    } else {
      LoadState.Loaded(arrange(pack, cards))
    }
  }
    .catch { e ->
      bark("BoosterPackBuilder", LogPriority.ERROR, throwable = e) { "Could not load the booster pack ${screen.id}" }
      emit(LoadState.Error)
    }
    .flowOn(dispatcherProvider.computation)

  /** A pack has no boards, so its cards are arranged as those of the game's main one. */
  private fun arrange(pack: BoosterPack, cards: List<Stacked<Card>>): LoadedBoosterPack {
    val definition = checkNotNull(games[pack.game]) { "This build has no ${pack.game}" }
    val board = definition.boards.first()
    return LoadedBoosterPack(
      boosterPack = pack,
      sections = definition.sections(board, cards).toImmutableList(),
      counters = definition.counters(DeckContents(pack.game, format = null, mapOf(board.id to cards)))
        .toImmutableList(),
    )
  }

  private fun pagerAt(card: Card) =
    CardDetailPagerScreen(PagedCards.AsBoosterPack(CardDetailScreen(card, packId = screen.id), screen.id))
}
