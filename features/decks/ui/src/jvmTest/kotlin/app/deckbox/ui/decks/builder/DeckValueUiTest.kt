package app.deckbox.ui.decks.builder

import androidx.compose.foundation.layout.size
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.unit.dp
import app.deckbox.common.compose.theme.DeckBoxTheme
import app.deckbox.common.compose.widgets.CatalogStatusPresenter
import app.deckbox.common.test.catalog.FakeCatalogConnection
import app.deckbox.common.test.coroutines.testDispatcherProvider
import app.deckbox.common.test.time.FakeFatherTime
import app.deckbox.core.cards.stack
import app.deckbox.core.catalog.CatalogAccess
import app.deckbox.core.catalog.CatalogMode
import app.deckbox.core.games.Game
import app.deckbox.core.pricing.Money
import app.deckbox.core.pricing.PriceRefresh
import app.deckbox.core.pricing.Subtotal
import app.deckbox.core.pricing.Valuation
import app.deckbox.features.boosterpacks.test.user.FakeUserBoosterPackRepository
import app.deckbox.features.cards.test.catalog.FakeCatalogCardRepository
import app.deckbox.features.cards.test.user.FakeUserCardRepository
import app.deckbox.features.decks.api.screen.DeckBuilderScreen
import app.deckbox.features.decks.test.user.FakeUserDeckRepository
import app.deckbox.features.settings.api.screen.SettingsScreen
import app.deckbox.games.api.GameDefinitions
import app.deckbox.games.api.Validation
import app.deckbox.games.api.ui.LocalGameUis
import app.deckbox.games.pokemon.impl.PokemonGameDefinition
import app.deckbox.games.pokemon.ui.PokemonGameUi
import app.deckbox.network.catalog.NoChargedFailures
import app.deckbox.ui.decks.deckSummary
import app.deckbox.ui.pricing.ValuePresenter
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import com.slack.circuit.overlay.ContentWithOverlays
import com.slack.circuit.test.FakeNavigator
import java.io.File
import javax.imageio.ImageIO
import kotlin.test.Test
import kotlin.time.Instant
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher

/** The deck's value in the builder's sheet, with the presenter. Also writes each state to `build/renders`, to look at. */
@OptIn(ExperimentalTestApi::class, ExperimentalCoroutinesApi::class)
class DeckValueUiTest {

  private val repository = FakeUserDeckRepository().apply {
    deck.value = deckSummary("deck", name = "Demo deck").deck
    contents.value = contentsOf(charmander.stack(4), fireEnergy.stack(56))
    validations.value = mapOf(null to Validation.Valid)
  }
  private val connection = FakeCatalogConnection()
  private val navigator = FakeNavigator(DeckBuilderScreen("deck"))

  @Test
  fun aTotal() = valueTest {
    repository.value.value = value(priced = 60)
    setBuilder()

    show("All 60 cards priced.")
    capture("total")
  }

  @Test
  fun aPartialAndStaleTotalInBackendModeHasNoButton() = valueTest {
    repository.value.value = value(priced = 55, unpriced = 5, stale = 41)
    setBuilder()

    show("5 of 60 cards have no price.")
    show("41 prices older than 2 days", substring = true)
    onNodeWithText("Refresh prices", substring = true).assertDoesNotExist()
    capture("partial-stale-backend")
  }

  @Test
  fun aTotalInTwoCurrencies() = valueTest {
    repository.value.value =
      value(priced = 44).let { it.copy(it.subtotals + Subtotal(Money(8_640, "JPY"), 16), pricedCards = 60) }
    setBuilder()

    show("Amounts in different currencies are not combined.")
    capture("two-currencies")
  }

  @Test
  fun noPriceAtAll() = valueTest {
    repository.value.value = value(unpriced = 60)
    setBuilder()

    show("60 of 60 cards have no price.")
    capture("none")
  }

  @Test
  fun cardsThatScrydexDoesNotHave() = valueTest {
    repository.value.value = value(priced = 58, missing = 2)
    setBuilder()

    show("2 of 60 cards were not found on Scrydex.")
    capture("missing-cards")
  }

  @Test
  fun loading() = valueTest {
    repository.value.value = value(notLoaded = 60)
    repository.priceRefresh.value = PriceRefresh.Automatic
    repository.onRefreshPrices = { awaitCancellation() }
    setBuilder()

    onNodeWithContentDescription("Loading prices").performScrollTo().assertIsDisplayed()
    capture("loading")
  }

  @Test
  fun refreshingWithSomeStored() = valueTest {
    repository.value.value = value(priced = 48, notLoaded = 12)
    repository.priceRefresh.value = PriceRefresh.Automatic
    repository.onRefreshPrices = { awaitCancellation() }
    setBuilder()

    show("Loading prices…")
    capture("refreshing")
  }

  @Test
  fun couldNotLoad() = valueTest {
    repository.value.value = value(notLoaded = 60)
    repository.priceRefresh.value = PriceRefresh.Automatic
    repository.onRefreshPrices = { Result.failure(IllegalStateException("offline")) }
    setBuilder()

    show("Prices could not be loaded.")
    show("Retry")
    capture("could-not-load")

    repository.onRefreshPrices = {
      repository.value.value = value(priced = 60)
      repository.priceRefresh.value = PriceRefresh.None
      Result.success(Unit)
    }
    onNodeWithText("Retry").performClick()
    show("All 60 cards priced.")
    assertThat(repository.priceRefreshes).containsExactly("deck", "deck")
  }

  @Test
  fun inDirectModeTheRefreshSaysItsCostAndWaitsForATap() = valueTest {
    repository.value.value = value(priced = 60, stale = 41)
    repository.priceRefresh.value = PriceRefresh.OnRequest(credits = 1)
    repository.onRefreshPrices = { awaitCancellation() }
    setBuilder(CatalogMode.Direct)

    show("Refresh prices · about 1 credit")
    capture("stale-direct")
    assertThat(repository.priceRefreshes).isEmpty()

    onNodeWithText("Refresh prices · about 1 credit").performClick()
    show("Loading prices…")
    capture("refreshing-direct")
    assertThat(repository.priceRefreshes).containsExactly("deck")
  }

  @Test
  fun inDirectModeNothingStoredIsNotLoadedByItself() = valueTest {
    repository.value.value = value(notLoaded = 60)
    repository.priceRefresh.value = PriceRefresh.OnRequest(credits = 1)
    setBuilder(CatalogMode.Direct)

    show("Prices not loaded.")
    show("Refresh prices · about 1 credit")
    capture("not-loaded-direct")
    assertThat(repository.priceRefreshes).isEmpty()
  }

  @Test
  fun inDirectModeTheRefreshIsDisabledAtTheDailyLimit() = valueTest {
    connection.access = CatalogAccess.LimitReached
    repository.value.value = value(priced = 60, stale = 41)
    repository.priceRefresh.value = PriceRefresh.OnRequest(credits = 1)
    setBuilder(CatalogMode.Direct)

    show("Change it in Settings.")
    onNodeWithText("Refresh prices · about 1 credit").assertIsNotEnabled()
    capture("limit-reached-direct")
  }

  @Test
  fun inDirectModeWithoutAKeyStoredPricesHaveNoButton() = valueTest {
    connection.access = CatalogAccess.NoKey
    repository.value.value = value(priced = 60, stale = 41)
    repository.priceRefresh.value = PriceRefresh.OnRequest(credits = 1)
    setBuilder(CatalogMode.Direct)

    show("41 prices older than 2 days", substring = true)
    onNodeWithText("Refresh prices", substring = true).assertDoesNotExist()
    capture("no-key-direct")
  }

  @Test
  fun withNothingStoredANoticeSaysWhyNothingCanBeFetched() = Notices.forEach { (access, title) ->
    valueTest {
      connection.access = access
      repository.value.value = value(notLoaded = 60)
      repository.priceRefresh.value = PriceRefresh.OnRequest(credits = 1)
      setBuilder(CatalogMode.Direct)

      show(title)
      onNodeWithText("Deck value").assertDoesNotExist()
      if (access == CatalogAccess.NotInBuild) {
        onNodeWithText("Open settings").assertDoesNotExist()
      } else {
        show("Open settings")
      }
      capture("blocked-$access")
      assertThat(repository.priceRefreshes).isEmpty()
    }
  }

  @Test
  fun theNoticeLeadsToTheKeysPage() = valueTest {
    connection.access = CatalogAccess.NoKey
    repository.value.value = value(notLoaded = 60)
    setBuilder(CatalogMode.Direct)

    onNodeWithText("Open settings").performScrollTo().performClick()
    assertThat(runBlocking { navigator.awaitNextScreen() })
      .isEqualTo(SettingsScreen(SettingsScreen.Page.Scrydex))
  }

  @Test
  fun theNoticeDoesNotLeadToSettingsWithoutThePage() = Notices.forEach { (access, title) ->
    valueTest {
      connection.access = access
      connection.isInSettings = false
      repository.value.value = value(notLoaded = 60)
      repository.priceRefresh.value = PriceRefresh.OnRequest(credits = 1)
      setBuilder(CatalogMode.Direct)

      show(title)
      onNodeWithText("Open settings").assertDoesNotExist()
      capture("blocked-$access-hidden-pane")
    }
  }

  @Test
  fun theSummaryReturnsWhenAKeyIsSaved() = valueTest {
    connection.access = CatalogAccess.NoKey
    repository.value.value = value(notLoaded = 60)
    repository.priceRefresh.value = PriceRefresh.OnRequest(credits = 1)
    setBuilder(CatalogMode.Direct)
    onNodeWithText("Deck value").assertDoesNotExist()

    connection.access = CatalogAccess.Allowed
    show("Refresh prices · about 1 credit")
    assertThat(repository.priceRefreshes).isEmpty()
  }

  /** Made-up figures, at 1.50 for each card. */
  private fun value(priced: Int = 0, unpriced: Int = 0, notLoaded: Int = 0, missing: Int = 0, stale: Int = 0) =
    Valuation(
      subtotals = listOf(Subtotal(Money(150L * priced, "USD"), priced)).filter { priced > 0 },
      pricedCards = priced,
      unpricedCards = unpriced,
      notLoadedCards = notLoaded,
      missingCards = missing,
      stalePrices = stale,
      oldestPriceAt = Instant.parse("2026-12-21T09:30:00Z").takeIf { priced > 0 },
    )

  private fun ComposeUiTest.show(text: String, substring: Boolean = false) {
    onNodeWithText(text, substring = substring).performScrollTo().assertIsDisplayed()
  }

  private fun ComposeUiTest.capture(name: String) {
    waitForIdle()
    val image = onNodeWithTag(SCREEN).captureToImage().toAwtImage()
    ImageIO.write(image, "png", File("build/renders/deck-value-$name.png").apply { parentFile.mkdirs() })
  }

  private fun valueTest(block: ComposeUiTest.() -> Unit) =
    runDesktopComposeUiTest(width = 400, height = 800) { block() }

  /** With its sheet open. */
  private fun ComposeUiTest.setBuilder(mode: CatalogMode = CatalogMode.Backend) {
    val presenter = DeckBuilderPresenter(
      navigator = navigator,
      screen = DeckBuilderScreen("deck"),
      deckRepository = repository,
      boosterPackRepository = FakeUserBoosterPackRepository(),
      catalogCardRepository = FakeCatalogCardRepository(),
      userCardRepository = FakeUserCardRepository(),
      games = GameDefinitions(mapOf(Game.Pokemon to PokemonGameDefinition)),
      dispatcherProvider = testDispatcherProvider(UnconfinedTestDispatcher()),
      valuePresenter = ValuePresenter(CatalogStatusPresenter(connection, mode, FakeFatherTime(), NoChargedFailures)),
    )
    setContent {
      CompositionLocalProvider(LocalGameUis provides mapOf(Game.Pokemon to PokemonGameUi)) {
        DeckBoxTheme(useDarkColors = false) {
          Surface(Modifier.size(400.dp, 800.dp).testTag(SCREEN)) {
            ContentWithOverlays { DeckBuilder(presenter.present()) }
          }
        }
      }
    }
    // The title, which opens the sheet at the name
    onNode(hasText("Demo deck") and !hasSetTextAction()).performClick()
    waitForIdle()
  }

  private companion object {
    const val SCREEN = "screen"
    val Notices = mapOf(
      CatalogAccess.NotInBuild to "Prices are not available in this build.",
      CatalogAccess.NoKey to "Connect Scrydex to see prices.",
      CatalogAccess.LimitReached to "Today's credit limit is reached.",
    )
  }
}
