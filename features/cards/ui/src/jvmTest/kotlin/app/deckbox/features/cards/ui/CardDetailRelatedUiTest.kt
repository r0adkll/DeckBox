package app.deckbox.features.cards.ui

import androidx.compose.foundation.layout.size
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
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
import app.deckbox.core.cards.CardAttributes
import app.deckbox.core.catalog.CatalogMode
import app.deckbox.core.catalog.Freshness
import app.deckbox.core.games.Game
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
import app.deckbox.network.direct.KeyCheck
import app.deckbox.network.direct.ScrydexKeyState
import app.deckbox.network.direct.SecretStorageKind
import app.deckbox.network.test.FakeDirectModeUsage
import app.deckbox.network.test.FakeScrydexCredentialStore
import assertk.assertThat
import assertk.assertions.containsExactly
import com.slack.circuit.overlay.ContentWithOverlays
import com.slack.circuit.test.FakeNavigator
import java.io.File
import javax.imageio.ImageIO
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.time.Duration.Companion.days
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain

/**
 * The offer to load a related row, as a screen reader gets it. Also writes each state to `build/renders`, to look at.
 * `CardDetailRequestsTest` counts the requests.
 */
@OptIn(ExperimentalTestApi::class, ExperimentalCoroutinesApi::class)
class CardDetailRelatedUiTest {

  private val card = testPokemonCard("base1-4", "Demo card").run {
    copy(attributes = (attributes as CardAttributes.Pokemon).copy(evolvesFrom = listOf("Demo basic")))
  }
  private val catalog = FakeCatalogCardRepository()
  private val userCards = FakeUserCardRepository()
  private val credentials = FakeScrydexCredentialStore()
  private val usage = FakeDirectModeUsage()
  private val time = FakeFatherTime()

  @BeforeTest
  fun setUp() {
    // Paging uses it, and a desktop test has none
    Dispatchers.setMain(UnconfinedTestDispatcher())
    credentials.setState(ScrydexKeyState.Saved("0000", KeyCheck.NotChecked, SecretStorageKind.ThisRunOnly))
    userCards.cards.value = listOf(card)
  }

  @AfterTest
  fun tearDown() = Dispatchers.resetMain()

  @Test
  fun theOfferIsAButtonAndItsProgressAndFailureAreAnnounced() = runComposeUiTest {
    val gate = CompletableDeferred<Unit>()
    catalog.onFetchNextPage = {
      gate.await()
      Result.failure(IllegalStateException("offline"))
    }
    setScreen()

    waitUntil { onAllNodes(offers).fetchSemanticsNodes().size == 2 }
    // Each says which row it loads, so that they can be told apart
    onNodeWithContentDescription("Load Similar cards: Demo card · 1 credit").assertExists()
    onNodeWithContentDescription("Load Evolves from: Demo basic · 1 credit").assertExists()
    val first = { onAllNodes(offers).onFirst() }
    first().performScrollTo()
      .assertIsEnabled()
      .assertHasClickAction()
      .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
    capture("offer")

    first().performClick()
    waitUntilExactlyOneExists(hasText("Loading…"))
    onNodeWithText("Loading…").assert(isAnnounced).performScrollTo()
    onAllNodes(offers).assertCountEquals(1)
    capture("loading")

    gate.complete(Unit)
    waitUntilExactlyOneExists(hasText(FAILED))
    onNodeWithText(FAILED).assert(isAnnounced).performScrollTo()
    onAllNodes(offers).assertCountEquals(2)
    capture("failed")
  }

  @Test
  fun theNameOfAJapaneseRowIsTaggedWithItsLanguage() = runComposeUiTest {
    val japanese = testPokemonCard("sv3_ja-66", "リザードンex", language = "ja")
    userCards.cards.value = listOf(japanese)
    setScreen(japanese)

    val name = "Load Similar cards: リザードンex · 1 credit"
    waitUntilExactlyOneExists(hasText(name))
    val text = onNodeWithText(name).fetchSemanticsNode().config[SemanticsProperties.Text].single()
    assertThat(text.spanStyles.map { text.substring(it.start, it.end) }).containsExactly("リザードンex")
  }

  @Test
  fun atTheDailyLimitTheNoticeTakesThePlaceOfTheOffers() = runComposeUiTest {
    val priced = card.copy(
      variants = card.variants.map {
        it.copy(rawPrices = emptyList(), pricesFetchedAt = time.nowInstant())
      },
    )
    catalog.storedCards.value = listOf(StoredCard(priced, Freshness(time.nowInstant(), 7.days), prices = null))
    usage.dailyCreditLimit = 10
    usage.spentToday = 10
    setScreen()

    waitUntilExactlyOneExists(hasText("Today's credit limit is reached."))
    onNodeWithText("Today's credit limit is reached.").assert(isAnnounced).performScrollTo()
    onAllNodes(offers).assertCountEquals(0)
    capture("limit")
  }

  private fun ComposeUiTest.capture(name: String) {
    waitForIdle()
    val image = onNodeWithTag(SCREEN).captureToImage().toAwtImage()
    ImageIO.write(image, "png", File("build/renders/card-detail-related-$name.png").apply { parentFile.mkdirs() })
  }

  private fun ComposeUiTest.setScreen(shown: Card = card) {
    val mode = CatalogMode.Direct
    val status = catalogStatusPresenter(mode, credentials, usage, time)
    val presenter = CardDetailPresenter(
      navigator = FakeNavigator(CardDetailScreen(shown)),
      screen = CardDetailScreen(shown),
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
    val offers = hasContentDescription("Load ", substring = true)
    const val FAILED = "Could not load. Try again later."

    val isAnnounced = SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite)
  }
}
