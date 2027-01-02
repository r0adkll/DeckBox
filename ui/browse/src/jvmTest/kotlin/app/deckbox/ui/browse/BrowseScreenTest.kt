package app.deckbox.ui.browse

import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.LocalSaveableStateRegistry
import androidx.compose.runtime.saveable.SaveableStateRegistry
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import app.deckbox.backend.contract.CardDto
import app.deckbox.backend.contract.PageDto
import app.deckbox.backend.contract.search.Clause
import app.deckbox.backend.contract.search.PokemonFieldIds
import app.deckbox.common.compose.theme.DeckBoxTheme
import app.deckbox.common.compose.widgets.CatalogStatusPresenter
import app.deckbox.common.screens.BrowseScreen
import app.deckbox.common.test.catalog.FakeCatalogConnection
import app.deckbox.common.test.db.withTestCatalog
import app.deckbox.common.test.time.FakeFatherTime
import app.deckbox.core.catalog.CatalogAccess
import app.deckbox.core.catalog.CatalogMode
import app.deckbox.core.games.Game
import app.deckbox.expansions.test.catalog.FakeCatalogExpansionRepository
import app.deckbox.features.boosterpacks.test.user.FakeUserBoosterPackRepository
import app.deckbox.features.cards.impl.catalog.StoreCatalogCardRepository
import app.deckbox.features.decks.test.user.FakeUserDeckRepository
import app.deckbox.features.settings.test.FakeDisplaySettings
import app.deckbox.features.settings.test.FakeGameSettings
import app.deckbox.games.api.GameDefinitions
import app.deckbox.games.api.ui.LocalGameUis
import app.deckbox.games.pokemon.impl.PokemonGameDefinition
import app.deckbox.games.pokemon.ui.PokemonGameUi
import app.deckbox.network.catalog.GatedCatalogApi
import app.deckbox.network.catalog.NoChargedFailures
import app.deckbox.network.test.CatalogFixtures
import app.deckbox.network.test.FakeCatalogApi
import app.deckbox.network.test.FakeCatalogApi.Call
import app.deckbox.ui.filter.sheet.FieldSelection
import app.deckbox.ui.filter.sheet.FilterPresenter
import app.deckbox.ui.filter.sheet.FilterUiEvent
import com.slack.circuit.retained.LocalRetainedStateRegistry
import com.slack.circuit.retained.RetainedStateRegistry
import com.slack.circuit.runtime.Navigator
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain

/**
 * The screen and its presenter over the real repository and database, with [api] in place of the catalog.
 *
 * What a search finds has the name of the search: see [awaitResults].
 */
@OptIn(ExperimentalTestApi::class, ExperimentalCoroutinesApi::class)
abstract class BrowseScreenTest {

  protected val api = FakeCatalogApi()
  protected val connection = FakeCatalogConnection()
  protected val time = FakeFatherTime()

  @BeforeTest
  fun setUp() {
    // Paging uses it, and a desktop test has none
    Dispatchers.setMain(UnconfinedTestDispatcher())
    api.onSearchCards = { Result.success(CatalogFixtures.CardsPage.value) }
  }

  @AfterTest
  fun tearDown() = Dispatchers.resetMain()

  protected val common = PokemonFieldIds.RARITY to "Common"
  protected val rare = PokemonFieldIds.RARITY to "Rare"
  protected val holo = PokemonFieldIds.RARITY to "Rare Holo"

  protected val gameSettings = FakeGameSettings()
  protected val expansions = FakeCatalogExpansionRepository()
  protected var pageCount = 1
  protected var isShown by mutableStateOf(true)
  protected var registry by mutableStateOf<SaveableStateRegistry?>(null)
  protected lateinit var state: BrowseUiState
  private lateinit var presenter: BrowsePresenter

  /**
   * Runs [block] on a screen in direct mode that shows the results of [filters], as if the user had just chosen them.
   * Nothing but those results is stored, and the calls until then are not in [api].
   *
   * The clock stands still in [block] except in [pass], so that no test depends on how fast the machine is.
   */
  protected fun filteredTest(
    vararg filters: Pair<String, String>,
    registry: SaveableStateRegistry? = null,
    block: ComposeUiTest.() -> Unit,
  ) = requestsTest(CatalogMode.Direct) {
    this@BrowseScreenTest.registry = registry
    api.onSearchCards = { answer(it) }
    // So that the search without filters is not made first
    connection.access = CatalogAccess.NoKey
    setBrowse()
    mainClock.autoAdvance = false
    pass(50)
    filterInSheet(*filters)
    connection.access = CatalogAccess.Allowed
    pass(50)
    awaitResults(filters.map { it.second }.sorted().joinToString(" "))
    api.calls.clear()
    block()
  }

  protected fun ComposeUiTest.filterInSheet(vararg filters: Pair<String, String>) {
    state.filterUiState.eventSink(FilterUiEvent.Open)
    pass(50)
    select(*filters)
    state.filterUiState.eventSink(FilterUiEvent.Close)
    pass(50)
  }

  protected fun ComposeUiTest.select(vararg filters: Pair<String, String>) {
    filters.groupBy({ it.first }, { it.second }).forEach { (field, values) ->
      state.filterUiState.eventSink(FilterUiEvent.Select(field, FieldSelection.Values(values.toSet())))
    }
    pass(50)
  }

  protected fun ComposeUiTest.remove(filter: String) {
    onNodeWithContentDescription("Remove filter: $filter").performClick()
    pass(20)
  }

  protected fun ComposeUiTest.type(text: String) {
    onNode(hasSetTextAction()).performTextReplacement(text)
    pass(20)
  }

  protected fun ComposeUiTest.pass(millis: Long) = mainClock.advanceTimeBy(millis)

  /** Lets the screen draw what other threads have loaded, in so little time that a pause does not end. */
  protected fun ComposeUiTest.awaitResults(name: String) = awaitNode(
    // A Japanese name is text, for its language
    hasContentDescription("$name 1") or hasText("$name 1", substring = true),
  )

  protected fun ComposeUiTest.awaitText(text: String) = awaitNode(hasText(text))

  protected fun ComposeUiTest.awaitNode(matcher: SemanticsMatcher) = waitUntil(timeoutMillis = TIMEOUT) {
    // Single milliseconds would never be a frame
    mainClock.advanceTimeByFrame()
    onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty()
  }

  protected fun answer(call: Call.SearchCards): Result<PageDto<CardDto>> {
    val first = (call.query.page - 1) * 100
    val size = if (pageCount > 1) 100 else 2
    return Result.success(
      CatalogFixtures.CardsPage.value.copy(
        items = (first + 1..first + size).map { number ->
          CatalogFixtures.CardsPage.value.items.first().copy(
            id = "${call.language}-${nameOf(call).replace(' ', '-')}-$number",
            name = "${nameOf(call)} $number",
            language = call.language,
            images = emptyList(),
          )
        },
        page = call.query.page,
        count = size,
        totalCount = size * pageCount,
        nextPage = (call.query.page + 1).takeIf { it <= pageCount },
      ),
    )
  }

  /** What was searched for, such as "char Common Rare". */
  protected fun nameOf(call: Call.SearchCards): String {
    val values = call.query.clauses.flatMap { (it as Clause.AnyOf).values }.sorted()
    return (listOfNotNull(call.query.text?.text) + values).joinToString(" ").ifEmpty { "all" }
  }

  protected fun requestsTest(mode: CatalogMode, block: ComposeUiTest.() -> Unit) =
    withTestCatalog { dao ->
      val scope = CoroutineScope(Dispatchers.Unconfined)
      presenter = BrowsePresenter(
        navigator = Navigator.NoOp,
        screen = BrowseScreen(Game.Pokemon),
        cardRepository = StoreCatalogCardRepository(GatedCatalogApi(api, connection), dao, mode, time, scope),
        expansionRepository = expansions,
        deckRepository = FakeUserDeckRepository(),
        boosterPackRepository = FakeUserBoosterPackRepository(),
        filterPresenter = FilterPresenter(),
        displaySettings = FakeDisplaySettings(),
        gameSettings = gameSettings,
        catalogStatusPresenter = CatalogStatusPresenter(connection, mode, time, NoChargedFailures),
        games = GameDefinitions(mapOf(Game.Pokemon to PokemonGameDefinition)),
      )
      runComposeUiTest(block = { block() })
    }

  protected fun ComposeUiTest.setBrowse() = setContent {
    CompositionLocalProvider(LocalGameUis provides mapOf(Game.Pokemon to PokemonGameUi)) {
      DeckBoxTheme { if (isShown) Saved { Screen() } }
    }
  }

  @Composable
  private fun Screen() {
    val current = presenter.present()
    SideEffect { state = current }
    Browse(current, Modifier.requiredSize(400.dp, 700.dp))
  }

  /** As Circuit keeps the state of a screen. Without a registry, results that were left would go on loading. */
  @Composable
  private fun Saved(content: @Composable () -> Unit) = CompositionLocalProvider(
    LocalSaveableStateRegistry provides (registry ?: LocalSaveableStateRegistry.current),
    LocalRetainedStateRegistry provides remember { RetainedStateRegistry() },
    content = content,
  )

  /** Paging works on threads that the test does not know of. */
  protected fun ComposeUiTest.settle() {
    repeat(5) {
      waitForIdle()
      Thread.sleep(50)
    }
    waitForIdle()
  }

  protected companion object {
    /** A little more than what the screen waits after the last change. */
    const val PAUSE = 520L

    /** Paging works on other threads, and a build machine is slow. */
    const val TIMEOUT = 20_000L
  }
}
