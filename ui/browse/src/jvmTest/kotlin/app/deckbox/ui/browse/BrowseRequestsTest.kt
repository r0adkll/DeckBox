package app.deckbox.ui.browse

import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.test.waitUntilExactlyOneExists
import androidx.compose.ui.unit.dp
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
import app.deckbox.network.test.CatalogFixtures
import app.deckbox.network.test.FakeCatalogApi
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
import kotlinx.datetime.LocalDateTime

/** How many searches Browse makes, counted at the API under the real repository and database. */
@OptIn(ExperimentalTestApi::class, ExperimentalCoroutinesApi::class)
class BrowseRequestsTest {

  private val api = FakeCatalogApi()
  private val connection = FakeCatalogConnection()
  private val time = FakeFatherTime()

  @BeforeTest
  fun setUp() {
    // Paging uses it, and a desktop test has none
    Dispatchers.setMain(UnconfinedTestDispatcher())
    api.onSearchCards = { Result.success(CatalogFixtures.CardsPage.value) }
  }

  @AfterTest
  fun tearDown() = Dispatchers.resetMain()

  @Test
  fun inDirectModeABlockedSearchIsNotMadeBecauseTheDailyCountStartedAgain() = requestsTest(CatalogMode.Direct) {
    connection.access = CatalogAccess.LimitReached
    setBrowse()
    waitUntilExactlyOneExists(hasText("Today's credit limit is reached."))

    connection.startNewDay()
    settle()
    assertThat(api.calls.size).isEqualTo(0)

    onNodeWithText("Retry").performClick()
    waitUntilExactlyOneExists(hasContentDescription("Charizard"))
    assertThat(api.calls.size).isEqualTo(1)
  }

  @Test
  fun aBlockedSearchIsMadeOnceTheUserEndsTheBlock() {
    for (mode in CatalogMode.entries) {
      for (reason in CatalogAccess.entries - CatalogAccess.Allowed) {
        api.calls.clear()
        requestsTest(mode) {
          connection.access = reason
          setBrowse()
          settle()
          assertThat(api.calls.size).isEqualTo(0)

          connection.access = CatalogAccess.Allowed
          waitUntilExactlyOneExists(hasContentDescription("Charizard"))
          assertThat(api.calls.size).isEqualTo(1)
        }
      }
    }
  }

  @Test
  fun inDirectModeARefreshThatTheLimitStoppedIsNotRepeated() = requestsTest(CatalogMode.Direct) {
    setBrowse()
    waitUntilExactlyOneExists(hasContentDescription("Charizard"))
    time.now = LocalDateTime(2040, 1, 1, 0, 0)
    connection.access = CatalogAccess.NoKey
    connection.access = CatalogAccess.Allowed
    waitUntilExactlyOneExists(hasText("Refresh · 1 credit"))
    api.onSearchCards = {
      connection.access = CatalogAccess.LimitReached
      Result.failure(IllegalStateException("limit"))
    }
    onNodeWithText("Refresh · 1 credit").performClick()
    waitUntil { api.calls.size == 2 }
    settle()

    connection.access = CatalogAccess.Allowed
    settle()

    assertThat(api.calls.size).isEqualTo(2)
  }

  private lateinit var presenter: BrowsePresenter

  private fun requestsTest(mode: CatalogMode, block: ComposeUiTest.() -> Unit) =
    withTestCatalog { dao ->
      val scope = CoroutineScope(Dispatchers.Unconfined)
      presenter = BrowsePresenter(
        navigator = Navigator.NoOp,
        screen = BrowseScreen(Game.Pokemon),
        cardRepository = StoreCatalogCardRepository(GatedCatalogApi(api, connection), dao, mode, time, scope),
        expansionRepository = FakeCatalogExpansionRepository(),
        deckRepository = FakeUserDeckRepository(),
        boosterPackRepository = FakeUserBoosterPackRepository(),
        filterPresenter = FilterPresenter(),
        displaySettings = FakeDisplaySettings(),
        gameSettings = FakeGameSettings(),
        catalogStatusPresenter = CatalogStatusPresenter(connection, mode, time),
        games = GameDefinitions(mapOf(Game.Pokemon to PokemonGameDefinition)),
      )
      runComposeUiTest(block = { block() })
    }

  private fun ComposeUiTest.setBrowse() = setContent {
    CompositionLocalProvider(LocalGameUis provides mapOf(Game.Pokemon to PokemonGameUi)) {
      DeckBoxTheme { Browse(presenter.present(), Modifier.requiredSize(400.dp, 700.dp)) }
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
