package app.deckbox.ui.decks.list

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import app.deckbox.core.coroutines.LoadState
import app.deckbox.core.decks.Deck
import app.deckbox.core.di.UiScope
import app.deckbox.core.logging.LogPriority
import app.deckbox.core.logging.bark
import app.deckbox.core.settings.DeckCardConfig
import app.deckbox.core.settings.SortOption
import app.deckbox.features.decks.api.DeckCardConfigurator
import app.deckbox.features.decks.api.screen.DeckBuilderScreen
import app.deckbox.features.decks.api.screen.DeckTextImporterScreen
import app.deckbox.features.decks.api.screen.DecksScreen
import app.deckbox.features.decks.api.ui.DeckExportOption
import app.deckbox.features.decks.api.ui.events.DeckCardEvent
import app.deckbox.features.decks.api.user.DeckSummary
import app.deckbox.features.decks.api.user.UserDeckRepository
import app.deckbox.features.decks.api.user.observeFormatTag
import app.deckbox.features.settings.api.DisplaySettings
import app.deckbox.features.settings.api.GameSettings.Companion.ENGLISH
import app.deckbox.features.settings.api.screen.SettingsScreen
import app.deckbox.games.api.DeckFormat
import app.deckbox.games.api.GameDefinitions
import app.deckbox.sharing.api.DeckShareAction
import app.deckbox.sharing.api.DeckShareAction.ExportType
import app.deckbox.sharing.api.ShareManager
import com.slack.circuit.codegen.annotations.CircuitInject
import com.slack.circuit.runtime.Navigator
import com.slack.circuit.runtime.presenter.Presenter
import dev.zacsweers.metro.Inject
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableMap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.runningFold
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
@CircuitInject(DecksScreen::class, UiScope::class)
@Inject
class DecksPresenter(
  private val navigator: Navigator,
  private val screen: DecksScreen,
  private val deckRepository: UserDeckRepository,
  private val games: GameDefinitions,
  private val deckCardConfigurator: DeckCardConfigurator,
  private val settings: DisplaySettings,
  private val shareManager: ShareManager,
) : Presenter<DecksUiState> {

  private val definition get() = games[screen.game]

  @Composable
  override fun present(): DecksUiState {
    val coroutineScope = rememberCoroutineScope()

    var attempt by remember { mutableIntStateOf(0) }
    val decksLoadState = key(attempt) {
      remember { observeOrderedDecks() }.collectAsState(LoadState.Loading).value
    }

    val deckCardConfig by remember {
      deckCardConfigurator.observeConfig()
    }.collectAsState(DeckCardConfig.DEFAULT)

    val deckSortOrder by remember {
      settings.observeDeckSortOrder()
    }.collectAsState()

    val shownDecks = remember { MutableStateFlow(emptySet<String>()) }
    val formatTags by remember {
      shownDecks
        .flatMapLatest { observeFormatTags(it) }
        // Keeps the tags of decks that were scrolled away, so that they do not pop in again on the way back
        .runningFold(emptyMap<String, DeckFormat>()) { known, checked -> known - checked.keys + checked.tags() }
        .map { it.toImmutableMap() }
    }.collectAsState(persistentMapOf())

    var textExportToConfirm by rememberSaveable { mutableStateOf<String?>(null) }

    return DecksUiState(
      game = screen.game,
      isLoading = decksLoadState is LoadState.Loading,
      isFailed = decksLoadState is LoadState.Error,
      deckCardConfig = deckCardConfig,
      deckSortOrder = deckSortOrder,
      decks = decksLoadState.dataOrNull ?: persistentListOf(),
      formatTags = formatTags,
      isTextExportWarningShown = textExportToConfirm != null,
    ) { event ->
      when (event) {
        is DecksUiEvent.CardEvent -> when (event.event) {
          DeckCardEvent.Clicked -> navigator.goTo(DeckBuilderScreen(event.deckId))
          DeckCardEvent.Delete -> coroutineScope.launch {
            deckRepository.delete(event.deckId)
          }

          DeckCardEvent.Duplicate -> coroutineScope.launch {
            deckRepository.duplicate(event.deckId)
          }

          is DeckCardEvent.Export -> coroutineScope.launchExport(event.deckId) { deck ->
            val isText = event.event.option == DeckExportOption.Text
            if (isText && hasCardsInOtherLanguages(deck.id)) {
              textExportToConfirm = deck.id
            } else {
              shareManager.share(DeckShareAction(deck, if (isText) ExportType.Text else ExportType.Image))
            }
          }
        }

        DecksUiEvent.ConfirmTextExport -> textExportToConfirm?.let { deckId ->
          textExportToConfirm = null
          coroutineScope.launchExport(deckId) { shareManager.share(DeckShareAction(it, ExportType.Text)) }
        }

        DecksUiEvent.DismissTextExport -> textExportToConfirm = null

        is DecksUiEvent.DecksShown -> shownDecks.value = event.deckIds
        DecksUiEvent.Retry -> attempt++
        DecksUiEvent.CreateNewDeck -> navigator.goTo(DeckBuilderScreen(deckRepository.createDraft(screen.game)))
        DecksUiEvent.OpenAppSettings -> navigator.goTo(SettingsScreen())
        is DecksUiEvent.ChangeSortOrder -> settings.deckSortOrder = event.sortOrder

        DecksUiEvent.ImportDeck -> navigator.goTo(DeckTextImporterScreen(screen.game))
      }
    }
  }

  /** Their lines in deck text may mean nothing to other tools. Design 0006, section 2. */
  private suspend fun hasCardsInOtherLanguages(deckId: String): Boolean =
    deckRepository.observeContents(deckId).first()?.cards.orEmpty().values.flatten().any { it.card.language != ENGLISH }

  /** The exporter and the system can both fail, such as for a deck that was just deleted. That must not end the app. */
  private fun CoroutineScope.launchExport(deckId: String, export: suspend (Deck) -> Unit) = launch {
    try {
      deckRepository.observeDeck(deckId).first()?.let { export(it) }
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      bark("DecksPresenter", LogPriority.ERROR, throwable = e) { "Could not export the deck $deckId" }
    }
  }

  /** In the legality order nothing is emitted until every deck has been checked, so the last order stays meanwhile. */
  private fun observeOrderedDecks(): Flow<LoadState<ImmutableList<DeckSummary>>> = combine(
    deckRepository.observeDecks().map { decks -> decks.filter { it.deck.game == screen.game } },
    settings.observeDeckSortOrder(),
    ::Pair,
  )
    .flatMapLatest { (decks, order) ->
      if (order == SortOption.Legality) {
        observeFormatTags(decks.mapTo(mutableSetOf()) { it.deck.id })
          .map { decks.orderedBy(order, definition?.formats.orEmpty(), it.tags()) }
      } else {
        flowOf(decks.orderedBy(order))
      }
    }
    .map<List<DeckSummary>, LoadState<ImmutableList<DeckSummary>>> { LoadState.Loaded(it.toImmutableList()) }
    .catch { e ->
      bark("DecksPresenter", LogPriority.ERROR, throwable = e) { "Could not load the decks" }
      @Suppress("UNCHECKED_CAST")
      emit(LoadState.Error as LoadState<ImmutableList<DeckSummary>>)
    }

  /** One deck that cannot be checked has no tag, and does not take the list down with it. */
  private fun observeFormatTag(deckId: String): Flow<DeckFormat?> =
    deckRepository.observeFormatTag(deckId, definition).catch { e ->
      bark("DecksPresenter", LogPriority.ERROR, throwable = e) { "Could not check the deck $deckId" }
      emit(null)
    }

  /** The format tag of each of these decks, or null for one without. */
  private fun observeFormatTags(deckIds: Set<String>): Flow<Map<String, DeckFormat?>> {
    // `combine` of nothing never emits
    if (deckIds.isEmpty()) return flowOf(emptyMap())
    return combine(deckIds.map { id -> observeFormatTag(id).map { id to it } }) { it.toMap() }
  }
}

private fun Map<String, DeckFormat?>.tags(): Map<String, DeckFormat> = buildMap {
  this@tags.forEach { (id, format) -> if (format != null) put(id, format) }
}
