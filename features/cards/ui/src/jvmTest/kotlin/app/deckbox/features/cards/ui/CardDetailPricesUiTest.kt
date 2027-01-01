package app.deckbox.features.cards.ui

import androidx.compose.foundation.layout.size
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.test.waitUntilExactlyOneExists
import androidx.compose.ui.unit.dp
import app.deckbox.common.compose.theme.DeckBoxTheme
import app.deckbox.common.test.fixtures.testPokemonCard
import app.deckbox.common.test.time.FakeFatherTime
import app.deckbox.core.cards.Card
import app.deckbox.core.cards.Price
import app.deckbox.core.catalog.CatalogMode
import app.deckbox.core.catalog.Freshness
import app.deckbox.core.games.Game
import app.deckbox.core.pricing.PriceRefresh
import app.deckbox.core.time.nowInstant
import app.deckbox.features.boosterpacks.test.user.FakeUserBoosterPackRepository
import app.deckbox.features.cards.api.catalog.StoredCard
import app.deckbox.features.cards.api.screen.CardDetailScreen
import app.deckbox.features.cards.test.catalog.FakeCatalogCardRepository
import app.deckbox.features.cards.test.user.FakeFavoriteRepository
import app.deckbox.features.cards.test.user.FakeUserCardRepository
import app.deckbox.features.collection.test.user.FakeUserCollectionRepository
import app.deckbox.features.decks.test.user.FakeUserDeckRepository
import app.deckbox.features.settings.test.FakeGameSettings
import app.deckbox.games.api.GameDefinitions
import app.deckbox.games.api.ui.LocalGameUis
import app.deckbox.games.pokemon.impl.PokemonGameDefinition
import app.deckbox.games.pokemon.ui.PokemonGameUi
import app.deckbox.network.catalog.CatalogSource
import app.deckbox.network.direct.KeyCheck
import app.deckbox.network.direct.ScrydexKeyState
import app.deckbox.network.direct.SecretStorageKind
import app.deckbox.network.test.FakeDirectModeUsage
import app.deckbox.network.test.FakeScrydexCredentialStore
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import com.slack.circuit.overlay.ContentWithOverlays
import com.slack.circuit.test.FakeNavigator
import java.io.File
import javax.imageio.ImageIO
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain

/** The price card on the screen, with the presenter. Also writes each state to `build/renders`, to look at. */
@OptIn(ExperimentalTestApi::class, ExperimentalCoroutinesApi::class)
class CardDetailPricesUiTest {

  private val card = testPokemonCard("base1-4", "Demo card", variants = listOf("holofoil", "reverseHolofoil"))
  private val catalog = FakeCatalogCardRepository()
  private val userCards = FakeUserCardRepository()
  private val credentials = FakeScrydexCredentialStore()
  private val usage = FakeDirectModeUsage()
  private val time = FakeFatherTime()

  @BeforeTest
  fun setUp() {
    // Paging uses it, and a desktop test has none
    Dispatchers.setMain(UnconfinedTestDispatcher())
  }

  @AfterTest
  fun tearDown() = Dispatchers.resetMain()

  @Test
  fun freshPricesAndAVariantWithout() = runComposeUiTest {
    store(priced(2.hours))
    setScreen()

    show("Lightly Played")
    onNodeWithText("Refresh prices", substring = true).assertDoesNotExist()
    capture("fresh")

    onNode(hasContentDescription("Reverse Holofoil", substring = true)).performScrollTo().performClick()
    show("No prices for this variant.")
    capture("variant-has-none")
  }

  @Test
  fun stalePricesInBackendMode() = runComposeUiTest {
    store(priced(3.days))
    setScreen()

    show("Lightly Played")
    onNodeWithText("Refresh prices", substring = true).assertDoesNotExist()
    capture("stale-backend")
  }

  @Test
  fun yenPrices() = runComposeUiTest {
    store(priced(2.hours, scale = 150, currency = "JPY"))
    setScreen()

    show("Lightly Played")
    capture("yen")
  }

  @Test
  fun aCardWithoutPrices() = runComposeUiTest {
    val checkedAt = time.nowInstant()
    store(card.copy(variants = card.variants.map { it.copy(rawPrices = emptyList(), pricesFetchedAt = checkedAt) }))
    setScreen()

    show("Scrydex has no prices for this card.")
    capture("none")
  }

  @Test
  fun loadingPrices() = runComposeUiTest {
    userCards.cards.value = listOf(card)
    catalog.priceRefresh.value = PriceRefresh.Automatic
    catalog.onRefreshPrices = { awaitCancellation() }
    setScreen()

    waitUntilExactlyOneExists(hasContentDescription("Loading prices"))
    onNode(hasContentDescription("Loading prices")).performScrollTo()
    capture("loading")
  }

  @Test
  fun pricesThatCouldNotBeLoadedAreTriedAgain() = runComposeUiTest {
    userCards.cards.value = listOf(card)
    catalog.priceRefresh.value = PriceRefresh.Automatic
    catalog.onRefreshPrices = { Result.failure(IllegalStateException("offline")) }
    setScreen()

    show("Prices could not be loaded.")
    onNodeWithText("Retry").performScrollTo()
    capture("could-not-load")

    catalog.onRefreshPrices = {
      store(priced(0.hours))
      Result.success(Unit)
    }
    onNodeWithText("Retry").performClick()
    show("Lightly Played")
  }

  @Test
  fun aCardThatIsNotOnScrydexIsAnnouncedAndCanBeTriedAgain() = runComposeUiTest {
    userCards.cards.value = listOf(card)
    catalog.priceRefresh.value = PriceRefresh.Automatic
    catalog.onRefreshPrices = {
      catalog.missingCards.value = setOf(card.key)
      catalog.priceRefresh.value = PriceRefresh.None
      Result.success(Unit)
    }
    setScreen()

    show("This card was not found on Scrydex.")
    onNodeWithText("This card was not found on Scrydex.").assert(isAnnounced)
    onNodeWithText("Check your connection", substring = true).assertDoesNotExist()
    onNodeWithText("Retry").performScrollTo()
    capture("missing")
    assertThat(catalog.priceRefreshes).containsExactly(listOf(card.key))

    onNodeWithText("Retry").performClick()
    waitUntil { catalog.refreshes.isNotEmpty() }
  }

  @Test
  fun inDirectModeTheRefreshSaysItsCostAndWaitsForATap() = runComposeUiTest {
    saveKey()
    store(priced(3.days))
    catalog.priceRefresh.value = PriceRefresh.OnRequest(credits = 1)
    setScreen(CatalogMode.Direct)

    show("Refresh prices · 1 credit")
    capture("stale-direct")
    assertThat(catalog.priceRefreshes).isEmpty()

    catalog.onRefreshPrices = { awaitCancellation() }
    onNodeWithText("Refresh prices · 1 credit").performClick()
    waitUntilExactlyOneExists(hasText("Loading prices…"))
    onNodeWithText("Loading prices…").assert(isAnnounced)
    onNodeWithText("Lightly Played").assertExists()
    capture("refreshing")
    assertThat(catalog.priceRefreshes).containsExactly(listOf(card.key))
  }

  @Test
  fun inDirectModeTheRefreshIsDisabledAtTheDailyLimit() = runComposeUiTest {
    saveKey()
    usage.spentToday = 150
    store(priced(3.days))
    catalog.priceRefresh.value = PriceRefresh.OnRequest(credits = 1)
    setScreen(CatalogMode.Direct)

    show("Change it in Settings.")
    onNodeWithText("Refresh prices · 1 credit").assertIsNotEnabled()
    capture("limit-reached")
  }

  @Test
  fun inDirectModeWithoutAKeyStoredPricesHaveNoButton() = runComposeUiTest {
    store(priced(3.days))
    catalog.priceRefresh.value = PriceRefresh.OnRequest(credits = 1)
    setScreen(CatalogMode.Direct)

    show("Lightly Played")
    onNodeWithText("Refresh prices", substring = true).assertDoesNotExist()
    capture("no-key")
  }

  @Test
  fun aCardThatCannotBeAskedForSaysWhyOnce() {
    val cases = listOf(
      Triple("not-in-build", CatalogSource.None, "The card catalog is not available in this build."),
      Triple("no-key", CatalogSource.Direct, "Connect Scrydex to browse cards."),
      Triple("limit", CatalogSource.Direct, "Today's credit limit is reached."),
    )
    for ((name, source, title) in cases) {
      if (name == "limit") {
        saveKey()
        usage.spentToday = 150
      }
      runComposeUiTest {
        setScreen(CatalogMode.Direct, source)
        show(title)
        onNodeWithText(title).assert(isAnnounced)
        onNodeWithText("Open settings").run {
          if (source == CatalogSource.None) assertDoesNotExist() else assertExists()
        }
        capture("card-blocked-$name")
      }
    }
    assertThat(catalog.priceRefreshes).isEmpty()
    assertThat(catalog.refreshes).isEmpty()
  }

  @Test
  fun theUsersCardWithoutPricesSaysWhyInThePriceCard() {
    userCards.cards.value = listOf(card)
    catalog.priceRefresh.value = PriceRefresh.OnRequest(credits = 1)
    for (isInSettings in listOf(true, false)) {
      runComposeUiTest {
        setScreen(CatalogMode.Direct, isInSettings = isInSettings)
        show("Connect Scrydex to browse cards.")
        onNodeWithText("Open settings").run { if (isInSettings) assertExists() else assertDoesNotExist() }
        capture("own-card-no-key-${if (isInSettings) "settings" else "hidden"}")
      }
    }
  }

  private fun saveKey() =
    credentials.setState(ScrydexKeyState.Saved("0000", KeyCheck.NotChecked, SecretStorageKind.ThisRunOnly))

  private fun store(card: Card) {
    catalog.storedCards.value = listOf(StoredCard(card, Freshness(time.nowInstant(), 7.days), prices = null))
  }

  /** Made-up prices for the first variant, and none for the second. */
  private fun priced(age: Duration, scale: Int = 1, currency: String = "USD"): Card {
    val rows = listOf(
      Price.Raw("NM", market = 24.5 * scale, low = 20.0 * scale, currency = currency),
      Price.Raw("LP", market = 18.0 * scale, low = null, currency = currency),
    )
    val checkedAt = time.nowInstant() - age
    return card.copy(
      variants = card.variants.mapIndexed { index, variant ->
        variant.copy(rawPrices = rows.takeIf { index == 0 }.orEmpty(), pricesFetchedAt = checkedAt)
      },
    )
  }

  private fun ComposeUiTest.show(text: String) {
    waitUntilExactlyOneExists(hasText(text))
    onNodeWithText(text).performScrollTo()
  }

  private fun ComposeUiTest.capture(name: String) {
    waitForIdle()
    val image = onNodeWithTag(SCREEN).captureToImage().toAwtImage()
    ImageIO.write(image, "png", File("build/renders/card-detail-prices-$name.png").apply { parentFile.mkdirs() })
  }

  private fun ComposeUiTest.setScreen(
    mode: CatalogMode = CatalogMode.Backend,
    source: CatalogSource = if (mode == CatalogMode.Direct) CatalogSource.Direct else CatalogSource.Open,
    isInSettings: Boolean = true,
  ) {
    val status = catalogStatusPresenter(mode, credentials, usage, time, source, isInSettings)
    val presenter = CardDetailPresenter(
      navigator = FakeNavigator(CardDetailScreen(card)),
      screen = CardDetailScreen(card),
      catalogCardRepository = catalog,
      userCardRepository = userCards,
      favoriteRepository = FakeFavoriteRepository(),
      deckRepository = FakeUserDeckRepository(),
      boosterPackRepository = FakeUserBoosterPackRepository(),
      collectionRepository = FakeUserCollectionRepository(),
      gameDefinitions = GameDefinitions(mapOf(Game.Pokemon to PokemonGameDefinition)),
      gameSettings = FakeGameSettings(),
      catalogMode = mode,
      pricesPresenter = CardPricesPresenter(catalog, mode, status, time),
    )
    setContent {
      CompositionLocalProvider(LocalGameUis provides mapOf(Game.Pokemon to PokemonGameUi)) {
        DeckBoxTheme(useDarkColors = false) {
          Surface(Modifier.size(400.dp, 800.dp).testTag(SCREEN)) {
            ContentWithOverlays { CardDetail(presenter.present()) }
          }
        }
      }
    }
  }

  private companion object {
    const val SCREEN = "screen"

    val isAnnounced = SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite)
  }
}
