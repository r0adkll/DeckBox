package app.deckbox.ui.expansions.detail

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
import app.deckbox.expansions.screen.ExpansionDetailScreen
import app.deckbox.expansions.test.catalog.FakeCatalogExpansionRepository
import app.deckbox.features.cards.impl.catalog.StoreCatalogCardRepository
import app.deckbox.features.collection.test.user.FakeUserCollectionRepository
import app.deckbox.features.settings.test.FakeDisplaySettings
import app.deckbox.games.api.GameDefinitions
import app.deckbox.games.pokemon.impl.PokemonGameDefinition
import app.deckbox.network.catalog.GatedCatalogApi
import app.deckbox.network.catalog.NoChargedFailures
import app.deckbox.network.test.CatalogFixtures
import app.deckbox.network.test.FakeCatalogApi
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

  /** Runs [block] with the screen open at the daily limit, and no card stored. */
  private fun requestsTest(mode: CatalogMode, block: ComposeUiTest.() -> Unit) =
    withTestCatalog { dao ->
      val scope = CoroutineScope(Dispatchers.Unconfined)
      val expansions = FakeCatalogExpansionRepository()
      expansions.expansion.value = stored(catalogExpansion("base1", "Base Set"))
      val presenter = ExpansionDetailPresenter(
        navigator = Navigator.NoOp,
        screen = ExpansionDetailScreen(expansionKey("base1")),
        expansionRepository = expansions,
        cardRepository = StoreCatalogCardRepository(GatedCatalogApi(api, connection), dao, mode, time, scope),
        collectionRepository = FakeUserCollectionRepository(),
        filterPresenter = FilterPresenter(),
        settings = FakeDisplaySettings(),
        catalogStatusPresenter = CatalogStatusPresenter(connection, mode, time, NoChargedFailures),
        games = GameDefinitions(mapOf(Game.Pokemon to PokemonGameDefinition)),
      )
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
}
