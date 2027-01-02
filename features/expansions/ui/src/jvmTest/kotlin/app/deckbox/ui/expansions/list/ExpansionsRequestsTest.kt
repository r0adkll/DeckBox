package app.deckbox.ui.expansions.list

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.test.waitUntilExactlyOneExists
import app.deckbox.common.compose.widgets.CatalogStatusPresenter
import app.deckbox.common.test.catalog.FakeCatalogConnection
import app.deckbox.common.test.db.withTestCatalog
import app.deckbox.common.test.time.FakeFatherTime
import app.deckbox.core.catalog.CatalogMode
import app.deckbox.core.games.Game
import app.deckbox.expansions.catalog.StoreCatalogExpansionRepository
import app.deckbox.expansions.screen.ExpansionsScreen
import app.deckbox.features.cards.test.user.FakeFavoriteRepository
import app.deckbox.features.collection.test.user.FakeUserCollectionRepository
import app.deckbox.features.settings.test.FakeDisplaySettings
import app.deckbox.features.settings.test.FakeGameSettings
import app.deckbox.games.api.GameDefinitions
import app.deckbox.games.pokemon.impl.PokemonGameDefinition
import app.deckbox.network.test.CatalogFixtures
import app.deckbox.network.test.FakeCatalogApi
import app.deckbox.ui.expansions.setScene
import assertk.assertThat
import assertk.assertions.isEmpty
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

/** How often the list of expansions is fetched in direct mode, counted under the real repository and database. */
@OptIn(ExperimentalTestApi::class, ExperimentalCoroutinesApi::class)
class ExpansionsRequestsTest {

  private val api = FakeCatalogApi().apply { remembersFailures = true }
  private val time = FakeFatherTime()
  private var isShown by mutableStateOf(true)

  @BeforeTest
  fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

  @AfterTest
  fun tearDown() = Dispatchers.resetMain()

  @Test
  fun aListThatFailedAndWasPaidForIsSentAgainOnlyByATap() {
    fail()
    requestsTest {
      awaitText("Retry · at least")
      answer()

      reopen()
      awaitText("Retry · at least")
      assertThat(api.calls.size).isEqualTo(1)
      assertThat(api.forgotten).isEmpty()

      tap("Retry · at least")
      awaitText("Found")
      assertThat(api.calls.size).isEqualTo(2)
      assertThat(api.forgotten.size).isEqualTo(1)
    }
  }

  @Test
  fun aRefreshIsSentAtEachTap() {
    answer()
    requestsTest {
      awaitText("Found")
      time.now = LocalDateTime(2040, 1, 1, 0, 0)
      fail()
      reopen()
      awaitText("1 credit")
      assertThat(api.calls.size).isEqualTo(1)

      tap("1 credit")
      waitUntil(timeoutMillis = TIMEOUT) { api.calls.size == 2 }
      waitForIdle()
      tap("1 credit")
      waitUntil(timeoutMillis = TIMEOUT) { api.calls.size == 3 }
      assertThat(api.forgotten.size).isEqualTo(1)

      // The screen no longer knows of the failure
      reopen()
      awaitText("1 credit")
      assertThat(api.calls.size).isEqualTo(3)
      tap("1 credit")
      waitUntil(timeoutMillis = TIMEOUT) { api.calls.size == 4 }
      assertThat(api.forgotten.size).isEqualTo(1)
    }
  }

  private fun fail() {
    api.onGetExpansions = { Result.failure(IllegalStateException("500")) }
  }

  private fun answer() {
    val list = CatalogFixtures.Expansions.value.takeLast(1).map { it.copy(name = "Found") }
    api.onGetExpansions = { Result.success(list) }
  }

  private fun requestsTest(block: ComposeUiTest.() -> Unit) = withTestCatalog { dao ->
    val scope = CoroutineScope(Dispatchers.Unconfined)
    val presenter = ExpansionsPresenter(
      navigator = Navigator.NoOp,
      screen = ExpansionsScreen(Game.Pokemon),
      expansionRepository = StoreCatalogExpansionRepository(api, dao, CatalogMode.Direct, time, scope),
      favoriteRepository = FakeFavoriteRepository(),
      collectionRepository = FakeUserCollectionRepository(),
      displaySettings = FakeDisplaySettings(),
      gameSettings = FakeGameSettings(),
      catalogStatusPresenter = CatalogStatusPresenter(FakeCatalogConnection(), CatalogMode.Direct, time, api),
      games = GameDefinitions(mapOf(Game.Pokemon to PokemonGameDefinition)),
    )
    runComposeUiTest {
      setScene { if (isShown) Expansions(presenter.present()) }
      block()
    }
  }

  private fun ComposeUiTest.awaitText(text: String) {
    waitUntilExactlyOneExists(hasText(text, substring = true), TIMEOUT)
    waitForIdle()
  }

  private fun ComposeUiTest.tap(text: String) {
    onNode(hasText(text, substring = true)).performClick()
  }

  private fun ComposeUiTest.reopen() {
    isShown = false
    waitForIdle()
    isShown = true
  }

  private companion object {
    /** In milliseconds. Long, because a CI runner can be busy. */
    const val TIMEOUT = 20_000L
  }
}
