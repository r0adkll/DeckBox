package app.deckbox.ui.expansions.detail

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.test.waitUntilExactlyOneExists
import app.deckbox.common.compose.widgets.CatalogStatusPresenter
import app.deckbox.common.test.catalog.FakeCatalogConnection
import app.deckbox.common.test.db.withTestCatalog
import app.deckbox.common.test.time.FakeFatherTime
import app.deckbox.core.catalog.CatalogAccess
import app.deckbox.core.catalog.CatalogMode
import app.deckbox.core.games.Game
import app.deckbox.db.catalog.CatalogDao
import app.deckbox.expansions.catalog.CatalogExpansionRepository
import app.deckbox.expansions.catalog.StoreCatalogExpansionRepository
import app.deckbox.expansions.screen.ExpansionDetailScreen
import app.deckbox.expansions.test.catalog.FakeCatalogExpansionRepository
import app.deckbox.features.cards.impl.catalog.StoreCatalogCardRepository
import app.deckbox.features.collection.test.user.FakeUserCollectionRepository
import app.deckbox.features.settings.test.FakeDisplaySettings
import app.deckbox.games.api.GameDefinitions
import app.deckbox.games.pokemon.impl.PokemonGameDefinition
import app.deckbox.network.catalog.GatedCatalogApi
import app.deckbox.network.test.CatalogFixtures
import app.deckbox.network.test.FakeCatalogApi
import app.deckbox.network.test.FakeCatalogApi.Call
import app.deckbox.ui.expansions.catalogExpansion
import app.deckbox.ui.expansions.expansionKey
import app.deckbox.ui.expansions.setScene
import app.deckbox.ui.expansions.stored
import app.deckbox.ui.filter.sheet.FilterPresenter
import assertk.assertThat
import assertk.assertions.isEqualTo
import com.slack.circuit.runtime.Navigator
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain

/** How many requests an expansion's cards take, counted at the API under the real repository and database. */
@OptIn(ExperimentalTestApi::class, ExperimentalCoroutinesApi::class)
class ExpansionDetailRequestsTest {

  private val api = FakeCatalogApi()
  private val connection = FakeCatalogConnection()
  private val time = FakeFatherTime()

  @BeforeTest
  fun setUp() {
    // Paging uses it, and a desktop test has none
    Dispatchers.setMain(UnconfinedTestDispatcher())
    api.onGetExpansionCards = { Result.success(CatalogFixtures.CardsPage.value) }
  }

  @AfterTest
  fun tearDown() = Dispatchers.resetMain()

  @Test
  fun inDirectModeANewDayFetchesNothing() = requestsTest(CatalogMode.Direct) {
    connection.startNewDay()
    settle()
    assertThat(api.calls.size).isEqualTo(0)

    onNodeWithText("Retry · 1 credit").performClick()
    waitUntilExactlyOneExists(hasContentDescription("Charizard"))
    assertThat(api.calls.size).isEqualTo(1)
  }

  @Test
  fun inBackendModeTheEndOfABlockFetches() = requestsTest(CatalogMode.Backend) {
    connection.startNewDay()
    waitUntilExactlyOneExists(hasContentDescription("Charizard"))
    assertThat(api.calls.size).isEqualTo(1)
  }

  @Test
  fun inDirectModeAUserWhoRaisesTheLimitFetches() = requestsTest(CatalogMode.Direct) {
    connection.access = CatalogAccess.Allowed
    waitUntilExactlyOneExists(hasContentDescription("Charizard"))
    assertThat(api.calls.size).isEqualTo(1)
  }

  /** The expansion comes with the whole list, and the cards are a request of their own. */
  @Test
  fun inDirectModeWhatFailedAndWasPaidForIsSentAgainOnlyByATap() = withTestCatalog { dao ->
    api.remembersFailures = true
    api.onGetExpansion = { Result.failure(IllegalStateException("500")) }
    val scope = CoroutineScope(Dispatchers.Unconfined)
    val expansions = StoreCatalogExpansionRepository(api, dao, CatalogMode.Direct, time, scope)
    val presenter = presenter(CatalogMode.Direct, expansions, dao)
    var isShown by mutableStateOf(true)
    runComposeUiTest {
      setScene { if (isShown) ExpansionDetail(presenter.present()) }
      waitUntilExactlyOneExists(RetryList, TIMEOUT)
      api.onGetExpansion = { Result.success(CatalogFixtures.Expansions.value.first()) }

      isShown = false
      waitForIdle()
      isShown = true
      waitUntilExactlyOneExists(RetryList, TIMEOUT)
      settle()
      assertThat(api.calls.count { it is Call.GetExpansion }).isEqualTo(1)

      api.onGetExpansionCards = { Result.failure(IllegalStateException("500")) }
      onNode(RetryList).performClick()
      waitUntil(timeoutMillis = TIMEOUT) { api.calls.count { it is Call.GetExpansion } == 2 }
      settle()
      assertThat(api.calls.count { it is Call.GetExpansion }).isEqualTo(2)
      assertThat(api.forgotten.size).isEqualTo(1)
    }
  }

  @Test
  fun inDirectModeCardsThatFailedAndWerePaidForAreSentAgainOnlyByATap() = withTestCatalog { dao ->
    api.remembersFailures = true
    api.onGetExpansionCards = { Result.failure(IllegalStateException("500")) }
    val presenter = presenter(CatalogMode.Direct, storedExpansion(), dao)
    var isShown by mutableStateOf(true)
    runComposeUiTest {
      setScene { if (isShown) ExpansionDetail(presenter.present()) }
      waitUntilExactlyOneExists(hasText("Retry · 1 credit"), TIMEOUT)
      api.onGetExpansionCards = { Result.success(CatalogFixtures.CardsPage.value) }

      isShown = false
      waitForIdle()
      isShown = true
      waitUntilExactlyOneExists(hasText("Retry · 1 credit"), TIMEOUT)
      settle()
      assertThat(api.calls.size).isEqualTo(1)

      onNodeWithText("Retry · 1 credit").performClick()
      waitUntilExactlyOneExists(hasContentDescription("Charizard"), TIMEOUT)
      assertThat(api.calls.size).isEqualTo(2)
    }
  }

  private fun storedExpansion() = FakeCatalogExpansionRepository().apply {
    expansion.value = stored(catalogExpansion("base1", "Base Set"))
  }

  private fun presenter(mode: CatalogMode, expansions: CatalogExpansionRepository, dao: CatalogDao) =
    ExpansionDetailPresenter(
      navigator = Navigator.NoOp,
      screen = ExpansionDetailScreen(expansionKey("base1")),
      expansionRepository = expansions,
      cardRepository = StoreCatalogCardRepository(
        GatedCatalogApi(api, connection),
        dao,
        mode,
        time,
        CoroutineScope(Dispatchers.Unconfined),
      ),
      collectionRepository = FakeUserCollectionRepository(),
      filterPresenter = FilterPresenter(mode),
      settings = FakeDisplaySettings(),
      catalogStatusPresenter = CatalogStatusPresenter(connection, mode, time, api),
      games = GameDefinitions(mapOf(Game.Pokemon to PokemonGameDefinition)),
    )

  /** Runs [block] with the screen open at the daily limit, and no card stored. */
  private fun requestsTest(mode: CatalogMode, block: ComposeUiTest.() -> Unit) =
    withTestCatalog { dao ->
      val presenter = presenter(mode, storedExpansion(), dao)
      connection.access = CatalogAccess.LimitReached
      runComposeUiTest {
        setScene { ExpansionDetail(presenter.present()) }
        waitUntilExactlyOneExists(hasText("Today's credit limit is reached."))
        settle()
        assertThat(api.calls.size).isEqualTo(0)
        block()
      }
    }

  /** Paging works on threads that the test does not know of. */
  private fun ComposeUiTest.settle() {
    repeat(5) {
      waitForIdle()
      Thread.sleep(50)
    }
    waitForIdle()
  }

  private companion object {
    /** In milliseconds. Long, because a CI runner can be busy. */
    const val TIMEOUT = 20_000L

    /** How long the list is is not known. */
    val RetryList = hasText("Retry · at least", substring = true)
  }
}
