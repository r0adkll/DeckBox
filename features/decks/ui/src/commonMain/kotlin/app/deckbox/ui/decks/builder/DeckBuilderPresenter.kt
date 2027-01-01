package app.deckbox.ui.decks.builder

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import app.deckbox.common.screens.BoosterPackBuilderScreen
import app.deckbox.common.screens.BrowseScreen
import app.deckbox.core.cards.Card
import app.deckbox.core.cards.CardAttributes
import app.deckbox.core.cards.CardKey
import app.deckbox.core.cards.stack
import app.deckbox.core.coroutines.DispatcherProvider
import app.deckbox.core.coroutines.LoadState
import app.deckbox.core.coroutines.map
import app.deckbox.core.decks.DeckContents
import app.deckbox.core.di.UiScope
import app.deckbox.core.games.Game
import app.deckbox.core.logging.LogPriority
import app.deckbox.core.logging.bark
import app.deckbox.features.boosterpacks.api.user.UserBoosterPackRepository
import app.deckbox.features.cards.api.catalog.CatalogCardRepository
import app.deckbox.features.cards.api.screen.CardDetailPagerScreen
import app.deckbox.features.cards.api.screen.CardDetailScreen
import app.deckbox.features.cards.api.user.UserCardRepository
import app.deckbox.features.decks.api.screen.DeckBuilderScreen
import app.deckbox.features.decks.api.user.UserDeckRepository
import app.deckbox.features.decks.api.user.UserDeckRepository.Companion.MAIN_BOARD
import app.deckbox.features.decks.api.user.observeFormatTag
import app.deckbox.features.settings.api.screen.SettingsScreen
import app.deckbox.games.api.DeckCounter
import app.deckbox.games.api.DeckFormat
import app.deckbox.games.api.DeckSection
import app.deckbox.games.api.GameDefinitions
import app.deckbox.ui.pricing.ValuePresenter
import app.deckbox.ui.pricing.ValuedCards
import com.slack.circuit.codegen.annotations.CircuitInject
import com.slack.circuit.retained.collectAsRetainedState
import com.slack.circuit.retained.rememberRetained
import com.slack.circuit.runtime.Navigator
import com.slack.circuit.runtime.presenter.Presenter
import dev.zacsweers.metro.Inject
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableMap
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableMap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * Everything here is stored, so opening and editing a deck makes no request, except that [ValuePresenter] refreshes old
 * prices where that is free. Design 0001, section 5.2.
 */
@CircuitInject(DeckBuilderScreen::class, UiScope::class)
@Inject
class DeckBuilderPresenter(
  private val navigator: Navigator,
  private val screen: DeckBuilderScreen,
  private val deckRepository: UserDeckRepository,
  private val boosterPackRepository: UserBoosterPackRepository,
  private val catalogCardRepository: CatalogCardRepository,
  private val userCardRepository: UserCardRepository,
  private val games: GameDefinitions,
  private val dispatcherProvider: DispatcherProvider,
  private val valuePresenter: ValuePresenter,
) : Presenter<DeckBuilderUiState> {

  private val valuedCards = object : ValuedCards {
    override fun observeValue() = deckRepository.observeValue(screen.id)
    override fun observePriceRefresh() = deckRepository.observePriceRefresh(screen.id)
    override suspend fun refreshPrices() = deckRepository.refreshPrices(screen.id)
  }

  @Composable
  override fun present(): DeckBuilderUiState {
    val coroutineScope = rememberCoroutineScope()

    var attempt by rememberRetained { mutableIntStateOf(0) }
    val stored = key(attempt) { presentStored() }
    val session = stored.session
    val arrangement = stored.arrangement
    val check = stored.check
    val formatTag = stored.formatTag
    val value = valuePresenter.present(valuedCards)

    // As if the unchanged deck had just been left
    val isMissing = session == DeckSession.Missing
    LaunchedEffect(isMissing) {
      if (isMissing) {
        bark(TAG, LogPriority.WARN) { "There is no deck ${screen.id}" }
        navigator.pop()
      }
    }

    val sections = arrangement.dataOrNull?.sections
    val suggestions = remember(sections) { sections.orEmpty().mapNotNull { it.tip?.suggestion?.card } }
    val suggestedCards by rememberRetained(suggestions) {
      observeStoredCards(suggestions)
    }.collectAsRetainedState(persistentMapOf())

    return DeckBuilderUiState(
      session = session,
      formatTag = formatTag,
      // A deck that cannot be read has no sections to show, whatever its cards say
      sections = remember(session, arrangement) {
        if (session == DeckSession.Error) LoadState.Error else arrangement.map { it.sections }
      },
      counters = arrangement.dataOrNull?.counters ?: persistentListOf(),
      suggestedCards = suggestedCards,
      check = check,
      value = value.state,
      catalog = value.catalog,
    ) { event ->
      when (event) {
        DeckBuilderUiEvent.NavigateBack -> navigator.pop()
        DeckBuilderUiEvent.RetryDeck -> attempt++
        DeckBuilderUiEvent.RetryValue, DeckBuilderUiEvent.RefreshValue -> value.onRefresh()
        DeckBuilderUiEvent.OpenDirectModeSettings -> navigator.goTo(SettingsScreen(SettingsScreen.Page.Scrydex))
        // Nothing else can be done to a deck that is not there
        is DeckBuilderUiEvent.DeckEvent -> session.deckOrNull()?.let { coroutineScope.onEvent(it.id, it.game, event) }
      }
    }
  }

  /** What is read of the deck. Retained, so that it is there at once on the way back from Browse or a card. */
  @Composable
  private fun presentStored(): StoredDeck {
    val session by rememberRetained { observeSession() }.collectAsRetainedState(DeckSession.Loading)
    val arrangement by rememberRetained { observeArrangement() }.collectAsRetainedState(LoadState.Loading)
    val check by rememberRetained { observeCheck() }.collectAsRetainedState(LoadState.Loading)
    val formatTag by rememberRetained { observeFormatTag() }.collectAsRetainedState(null)
    return StoredDeck(session, arrangement, check, formatTag)
  }

  private fun CoroutineScope.onEvent(deckId: String, game: Game, event: DeckBuilderUiEvent.DeckEvent) {
    when (event) {
      is DeckBuilderUiEvent.AddCards -> navigator.goTo(
        BrowseScreen(game, deckId = deckId, board = event.board, pickerId = event.pickerId),
      )

      is DeckBuilderUiEvent.CardClick -> navigator.goTo(
        CardDetailPagerScreen(
          CardDetailPagerScreen.PagedCards.AsDeck(CardDetailScreen(event.card, deckId = deckId), deckId),
        ),
      )

      // No name is null, or clearing the field of a new deck would count as a change and store it
      is DeckBuilderUiEvent.EditName -> launchWrite {
        deckRepository.edit(deckId) { it.copy(name = event.name.ifEmpty { null }) }
      }

      is DeckBuilderUiEvent.EditDescription -> launchWrite {
        deckRepository.edit(deckId) { it.copy(description = event.description.ifEmpty { null }) }
      }

      is DeckBuilderUiEvent.IncrementCard -> launchWrite {
        deckRepository.addCards(deckId, listOf(event.card.stack(event.amount)))
      }

      is DeckBuilderUiEvent.DecrementCard -> launchWrite { deckRepository.removeCopies(deckId, event.card) }

      is DeckBuilderUiEvent.AddBoosterPack -> launchWrite {
        if (!deckRepository.addBoosterPack(deckId, event.packId)) {
          bark(TAG, LogPriority.WARN) { "Nothing was added from the booster pack ${event.packId}" }
        }
      }

      DeckBuilderUiEvent.NewBoosterPack ->
        navigator.goTo(BoosterPackBuilderScreen(boosterPackRepository.createDraft(game)))
    }
  }

  private fun observeSession(): Flow<DeckSession> = deckRepository.observeDeck(screen.id)
    .map { deck -> if (deck != null) DeckSession.Loaded(deck) else DeckSession.Missing }
    .catch { e ->
      logFailure(e, "load")
      emit(DeckSession.Error)
    }

  private fun observeArrangement(): Flow<LoadState<out Arrangement>> = deckRepository.observeContents(screen.id)
    .map { contents -> contents?.let { it.arrange() ?: error("This build has no ${it.game}") } }
    .flowOn(dispatcherProvider.computation)
    .asLoadState("arrange")

  private fun observeCheck(): Flow<LoadState<out DeckCheck>> = combine(
    deckRepository.observeValidation(screen.id),
    deckRepository.observeContents(screen.id),
  ) { validation, contents ->
    if (validation != null && contents != null) deckCheck(validation, contents, games[contents.game]) else null
  }.asLoadState("check")

  @OptIn(ExperimentalCoroutinesApi::class)
  private fun observeFormatTag(): Flow<DeckFormat?> = deckRepository.observeDeck(screen.id)
    .map { it?.game }
    .distinctUntilChanged()
    .flatMapLatest { game -> deckRepository.observeFormatTag(screen.id, game?.let { games[it] }) }
    .catch { e ->
      logFailure(e, "tag")
      emit(null)
    }

  /** Null if this build does not have the game. */
  private fun DeckContents.arrange(): Arrangement? {
    val definition = games[game] ?: return null
    // The other boards are not drawn until a game has them (design 0006, Appendix D)
    val board = definition.boards.first { it.id == MAIN_BOARD }
    return Arrangement(
      sections = definition.sections(board, cards[MAIN_BOARD].orEmpty()).toImmutableList(),
      counters = definition.counters(this).toImmutableList(),
    )
  }

  /**
   * Those of [keys] that are stored, from the catalog or else from the user's own cards. They are never fetched: a
   * suggestion is complete without its card. Design 0006, section 3 ("Tips").
   */
  private fun observeStoredCards(keys: List<CardKey>): Flow<ImmutableMap<CardKey, Card>> {
    if (keys.isEmpty()) return flowOf(persistentMapOf())
    val catalog = catalogCardRepository.observeCards(keys)
      .map { stored -> stored.map { it.card } }
      .emptyOnFailure()
    val snapshots = combine(keys.map { userCardRepository.observeCard(it) }) { it.filterNotNull() }.emptyOnFailure()
    return combine(snapshots, catalog) { ofUser, ofCatalog ->
      (ofUser + ofCatalog)
        // A card that this build cannot read cannot be added either
        .filter { it.attributes != CardAttributes.Unreadable }
        .associateBy { it.key }
        .toImmutableMap()
    }
  }

  private fun Flow<List<Card>>.emptyOnFailure(): Flow<List<Card>> = catch { e ->
    bark(TAG, LogPriority.WARN, throwable = e) { "Could not read the suggested cards" }
    emit(emptyList())
  }

  /** Null is a deck that is not there, and then the builder closes. */
  private fun <T : Any> Flow<T?>.asLoadState(action: String): Flow<LoadState<out T>> =
    map<T?, LoadState<out T>> { if (it != null) LoadState.Loaded(it) else LoadState.Loading }
      .catch { e ->
        logFailure(e, action)
        emit(LoadState.Error)
      }

  private fun logFailure(e: Throwable, action: String) =
    bark(TAG, LogPriority.ERROR, throwable = e) { "Could not $action the deck ${screen.id}" }

  /** A write can be refused, such as while the user's data is being deleted. That must not end the app. */
  private fun CoroutineScope.launchWrite(write: suspend () -> Unit) {
    launch {
      try {
        write()
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        logFailure(e, "change")
      }
    }
  }

  private class StoredDeck(
    val session: DeckSession,
    val arrangement: LoadState<out Arrangement>,
    val check: LoadState<out DeckCheck>,
    val formatTag: DeckFormat?,
  )

  private class Arrangement(
    val sections: ImmutableList<DeckSection>,
    val counters: ImmutableList<DeckCounter>,
  )

  private companion object {
    const val TAG = "DeckBuilder"
  }
}
