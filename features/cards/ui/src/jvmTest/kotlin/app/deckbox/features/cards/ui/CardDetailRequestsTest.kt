package app.deckbox.features.cards.ui

import androidx.compose.foundation.layout.size
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.TouchInjectionScope
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.test.waitUntilExactlyOneExists
import androidx.compose.ui.test.waitUntilNodeCount
import androidx.compose.ui.unit.dp
import app.deckbox.backend.contract.CardAttributesDto
import app.deckbox.backend.contract.CardBatchDto
import app.deckbox.backend.contract.CardDto
import app.deckbox.backend.contract.PricesDto
import app.deckbox.backend.contract.RawPriceDto
import app.deckbox.backend.contract.VariantDto
import app.deckbox.backend.contract.VariantPricesDto
import app.deckbox.common.compose.theme.DeckBoxTheme
import app.deckbox.common.test.db.withTestCatalog
import app.deckbox.common.test.fixtures.testPokemonCard
import app.deckbox.common.test.time.FakeFatherTime
import app.deckbox.core.cards.stack
import app.deckbox.core.catalog.CatalogMode
import app.deckbox.core.decks.DeckContents
import app.deckbox.core.games.Game
import app.deckbox.core.time.nowInstant
import app.deckbox.db.mapping.toCatalogCards
import app.deckbox.features.boosterpacks.test.user.FakeUserBoosterPackRepository
import app.deckbox.features.cards.api.screen.CardDetailPagerScreen
import app.deckbox.features.cards.api.screen.CardDetailPagerScreen.PagedCards
import app.deckbox.features.cards.api.screen.CardDetailScreen
import app.deckbox.features.cards.impl.catalog.StoreCatalogCardRepository
import app.deckbox.features.cards.test.user.FakeFavoriteRepository
import app.deckbox.features.cards.test.user.FakeUserCardRepository
import app.deckbox.features.cards.ui.pager.CardDetailPager
import app.deckbox.features.cards.ui.pager.CardDetailPagerPresenter
import app.deckbox.features.cards.ui.pager.CardDetailPagerUiState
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
import app.deckbox.network.test.CatalogFixtures
import app.deckbox.network.test.FakeCatalogApi
import app.deckbox.network.test.FakeDirectModeUsage
import app.deckbox.network.test.FakeScrydexCredentialStore
import assertk.assertThat
import assertk.assertions.isEqualTo
import com.slack.circuit.foundation.Circuit
import com.slack.circuit.foundation.CircuitCompositionLocals
import com.slack.circuit.foundation.CircuitContent
import com.slack.circuit.overlay.ContentWithOverlays
import com.slack.circuit.retained.rememberRetainedStateHolder
import com.slack.circuit.runtime.Navigator
import com.slack.circuit.runtime.screen.Screen
import com.slack.circuit.runtime.ui.ui
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain

/**
 * How many requests card detail and its pager make, counted at the API under the real repository and database. In direct
 * mode each costs the user a credit, so it takes opening something that is not stored, or a tap on what names the cost.
 */
@OptIn(ExperimentalTestApi::class, ExperimentalCoroutinesApi::class)
class CardDetailRequestsTest {

  private val api = FakeCatalogApi()
  private val time = FakeFatherTime()
  private val credentials = FakeScrydexCredentialStore()
  private val usage = FakeDirectModeUsage()
  private val decks = FakeUserDeckRepository()
  private val userCards = FakeUserCardRepository()

  /** An imported deck: its cards are stored without prices. */
  private val cards = (1..30).map { testPokemonCard("base1-$it", nameOf("base1-$it")) }
  private val tapped = CardDetailScreen(cards.first(), deckId = "deck")
  private val tappedElsewhere = CardDetailScreen(cards.first())
  private val deck = CardDetailPagerScreen(PagedCards.AsDeck(tapped, "deck"))

  private var shown: Screen? by mutableStateOf(null)

  // Paging uses it, and a desktop test has none
  @BeforeTest
  fun setUp() {
    Dispatchers.setMain(UnconfinedTestDispatcher())
    credentials.setState(ScrydexKeyState.Saved("0000", KeyCheck.NotChecked, SecretStorageKind.ThisRunOnly))
    decks.contents.value = DeckContents(
      Game.Pokemon,
      format = null,
      cards = mapOf("main" to cards.map { it.stack(1) }),
    )
    userCards.cards.value = cards
    api.onGetCards = { call -> Result.success(CardBatchDto(call.ids.map { dto(it, isPriced = true) })) }
    api.onGetPrices = { call -> Result.success(prices(call.ids)) }
    api.onSearchCards = { Result.success(page(listOf("base1-90"))) }
  }

  @AfterTest
  fun tearDown() = Dispatchers.resetMain()

  // region When a block ends

  @Test
  fun pricesAreNotFetchedBecauseTheDailyCountStartedAgain() = requestsTest {
    usage.dailyCreditLimit = 10
    usage.spentToday = 10
    open(tapped)
    assertThat(api.calls.size).isEqualTo(0)

    usage.spentToday = 0
    waitForIdle()
    assertThat(api.calls.size).isEqualTo(0)

    tap("Refresh prices · 1 credit")
    assertThat(api.calls.size).isEqualTo(1)
  }

  @Test
  fun aLimitThatWasRaisedTooLittleDoesNotMakeTheCountFetch() = requestsTest {
    usage.dailyCreditLimit = 10
    usage.spentToday = 15
    open(tapped)

    usage.dailyCreditLimit = 12
    waitForIdle()
    usage.spentToday = 0
    waitForIdle()

    assertThat(api.calls.size).isEqualTo(0)
  }

  @Test
  fun pricesAreFetchedOnceTheUserRaisesTheLimitOrSavesAKey() {
    val unblocks = listOf(
      { usage.spentToday = 10 } to { usage.dailyCreditLimit = 20 },
      { credentials.setState(ScrydexKeyState.NoKey) } to
        { credentials.setState(ScrydexKeyState.Saved("0000", KeyCheck.NotChecked, SecretStorageKind.ThisRunOnly)) },
    )
    for ((block, unblock) in unblocks) {
      usage.dailyCreditLimit = 10
      usage.spentToday = 0
      api.calls.clear()
      requestsTest {
        block()
        open(tapped)
        assertThat(api.calls.size).isEqualTo(0)

        // As in settings, with the card on the back stack
        leave()
        unblock()
        open(tapped)

        assertThat(api.calls.size).isEqualTo(1)
      }
    }
  }

  // endregion

  // region The pager

  @Test
  fun inDirectModeOnlyTheCardThatWasTappedFetchesItsPrices() = requestsTest {
    open(deck)
    assertThat(api.calls.size).isEqualTo(1)

    repeat(3) { swipe { swipeLeft() } }
    onAllNodesWithText("Prices not loaded.").fetchSemanticsNodes().let { assertThat(it.size).isEqualTo(1) }
    assertThat(api.calls.size).isEqualTo(1)

    tap("Refresh prices · 1 credit")
    assertThat(api.calls.size).isEqualTo(2)
  }

  @Test
  fun inDirectModeATapOnTheStripFetchesNothing() = requestsTest {
    open(deck)
    api.calls.clear()

    // Scrolls past two others
    onNodeWithContentDescription("Card 04").performClick()
    waitForIdle()

    onNodeWithText("Prices not loaded.").assertExists()
    assertThat(api.calls.size).isEqualTo(0)
  }

  @Test
  fun comingBackToTheTappedCardDoesNotRepeatAFailedFetch() = requestsTest {
    api.onGetCards = { Result.failure(IllegalStateException("offline")) }
    api.onGetPrices = { Result.failure(IllegalStateException("offline")) }
    open(deck)
    assertThat(api.calls.size).isEqualTo(1)

    repeat(3) { swipe { swipeLeft() } }
    repeat(3) { swipe { swipeRight() } }

    onNodeWithText("Retry · 1 credit").assertExists()
    assertThat(api.calls.size).isEqualTo(1)
  }

  @Test
  fun inBackendModeEveryCardFetchesItsPrices() = requestsTest(CatalogMode.Backend) {
    open(deck)
    repeat(3) { swipe { swipeLeft() } }

    // The other calls are the searches for related cards
    assertThat(api.calls.count { it is FakeCatalogApi.Call.GetPrices }).isEqualTo(4)
  }

  // endregion

  // region Related cards

  @Test
  fun inDirectModeOpeningACardSearchesNothingAndOffersEachRowWithItsCost() = requestsTest {
    open(tapped)

    assertThat(searches()).isEqualTo(0)
    onNodeWithText("Similar cards").assertExists()
    onNodeWithText("Evolves from").assertExists()
    assertOffers(2)
  }

  @Test
  fun aTapMakesOneSearchAndShowsItsRow() = requestsTest {
    open(tapped)

    load()
    assertThat(searches()).isEqualTo(1)
    assertOffers(1)
    awaitFoundCard()

    load()
    assertThat(searches()).isEqualTo(2)
    assertOffers(0)
  }

  @Test
  fun aSearchThatFindsNothingIsNotOfferedAgain() = requestsTest {
    api.onSearchCards = { Result.success(page(emptyList())) }
    open(tapped)

    load()

    waitUntilExactlyOneExists(hasText("No cards found"), ROW_TIMEOUT)
    assertOffers(1)
  }

  @Test
  fun aCardThatEvolvesFromNothingOffersOneSearch() = requestsTest {
    api.onGetCards = { call ->
      Result.success(CardBatchDto(call.ids.map { dto(it, isPriced = true).evolvingFromNothing() }))
    }
    val card = testPokemonCard("base1-31", "Basic")
    userCards.cards.value = listOf(card)
    open(CardDetailScreen(card))

    assertOffers(1)
    onNodeWithText("Evolves from").assertDoesNotExist()
    load()
    assertThat(searches()).isEqualTo(1)
    assertOffers(0)
  }

  @Test
  fun aSearchThatTheUserLeavesIsNotSentAgain() = requestsTest {
    val gate = CompletableDeferred<Unit>()
    api.onSearchCards = {
      gate.await()
      Result.success(page(listOf("base1-90")))
    }
    open(tapped)
    load()

    leave()
    open(tapped)
    onNodeWithText("Loading…").assertExists()
    assertOffers(1)
    gate.complete(Unit)
    waitForIdle()

    awaitFoundCard()
    assertThat(searches()).isEqualTo(1)
  }

  @Test
  fun aSearchThatFailedIsSentAgainOnlyOnATap() = requestsTest {
    api.onSearchCards = { Result.failure(IllegalStateException("offline")) }
    open(tapped)

    load()
    leave()
    open(tapped)

    onNodeWithText("Could not load. Try again later.").assertExists()
    assertOffers(2)
    assertThat(searches()).isEqualTo(1)

    api.onSearchCards = { Result.success(page(listOf("base1-90"))) }
    load()
    assertThat(searches()).isEqualTo(2)
    onNodeWithText("Could not load. Try again later.").assertDoesNotExist()
  }

  @Test
  fun aSearchThatSpendsTheLastCreditKeepsItsProgress() = requestsTest {
    usage.dailyCreditLimit = 10
    val gate = CompletableDeferred<Unit>()
    api.onSearchCards = {
      gate.await()
      Result.success(page(listOf("base1-90")))
    }
    open(tapped)
    load()

    usage.spentToday = 10
    waitForIdle()
    onNodeWithText("Loading…").assertExists()
    assertOffers(0)
    // For the other row
    onNodeWithText("Today's credit limit is reached.").assertExists()
    gate.complete(Unit)
    waitForIdle()

    awaitFoundCard()
    assertOffers(0)
  }

  @Test
  fun whileNothingCanBeAskedThereIsNoOffer() {
    val blocks = listOf(
      CatalogSource.Direct to { credentials.setState(ScrydexKeyState.NoKey) },
      CatalogSource.Direct to {
        usage.dailyCreditLimit = 10
        usage.spentToday = 10
      },
      CatalogSource.None to {},
    )
    for ((source, block) in blocks) {
      credentials.setState(ScrydexKeyState.Saved("0000", KeyCheck.NotChecked, SecretStorageKind.ThisRunOnly))
      usage.spentToday = 0
      api.calls.clear()
      requestsTest(source = source) {
        block()
        open(tapped)

        assertOffers(0)
        onNodeWithText("Similar cards").assertDoesNotExist()
        assertThat(api.calls.size).isEqualTo(0)
      }
    }
  }

  @Test
  fun onACardThatIsFullyStoredABlockIsSaidOnceInPlaceOfTheOffers() {
    val blocks = listOf(
      Triple(CatalogSource.Direct, "Connect Scrydex to browse cards.") {
        credentials.setState(ScrydexKeyState.NoKey)
      },
      Triple(CatalogSource.Direct, "Today's credit limit is reached.") {
        usage.dailyCreditLimit = 10
        usage.spentToday = 10
      },
      Triple(CatalogSource.None, "The card catalog is not available in this build.") {},
    )
    for ((source, notice, block) in blocks) {
      credentials.setState(ScrydexKeyState.Saved("0000", KeyCheck.NotChecked, SecretStorageKind.ThisRunOnly))
      usage.spentToday = 0
      api.calls.clear()
      requestsTest(source = source, storesPrices = true) {
        block()
        open(tapped)

        onAllNodesWithText(notice).assertCountEquals(1)
        assertOffers(0)
        assertThat(api.calls.size).isEqualTo(0)
      }
    }
  }

  @Test
  fun aBlockThatThePriceCardExplainsIsNotExplainedTwice() = requestsTest {
    credentials.setState(ScrydexKeyState.NoKey)
    open(tapped)

    onNodeWithText("Connect Scrydex to see prices.").assertExists()
    onNodeWithText("Connect Scrydex to browse cards.").assertDoesNotExist()
  }

  @Test
  fun aCardThatWasSwipedToOffersItsRowsAndSearchesNothing() = requestsTest {
    open(deck)

    swipe { swipeLeft() }

    assertOffers(2)
    assertThat(searches()).isEqualTo(0)
  }

  @Test
  fun inBackendModeTheRowsLoadByThemselves() = requestsTest(CatalogMode.Backend) {
    open(tapped)

    awaitFoundCard(rows = 2)
    assertThat(searches()).isEqualTo(2)
    assertOffers(0)
  }

  // endregion

  // region A failure that was paid for

  @Test
  fun pricesThatFailedAreSentAgainOnlyByATap() = requestsTest {
    api.remembersFailures = true
    api.onGetPrices = { Result.failure(IllegalStateException("500")) }
    open(tapped)
    waitUntilExactlyOneExists(hasText("Retry · 1 credit"), ROW_TIMEOUT)
    api.onGetPrices = { call -> Result.success(prices(call.ids)) }

    // Another screen of the same card, which fetches by itself and knows nothing of the first
    leave()
    open(tappedElsewhere)
    waitUntilExactlyOneExists(hasText("Retry · 1 credit"), ROW_TIMEOUT)
    assertThat(api.calls.size).isEqualTo(1)
    assertThat(api.forgotten.size).isEqualTo(0)

    tap("Retry · 1 credit")
    waitUntilExactlyOneExists(hasText("Near Mint · Market price"), ROW_TIMEOUT)
    assertThat(api.calls.size).isEqualTo(2)
    assertThat(api.forgotten.size).isEqualTo(1)
  }

  /** In the pager a card that was swiped to offers its prices, and does not know that they failed elsewhere. */
  @Test
  fun anOfferOfPricesIsSentAlsoIfTheyFailedOnAnotherScreen() = requestsTest {
    api.remembersFailures = true
    api.onGetPrices = { Result.failure(IllegalStateException("500")) }
    open(CardDetailScreen(cards[1]))
    waitUntilExactlyOneExists(hasText("Retry · 1 credit"), ROW_TIMEOUT)
    api.onGetPrices = { call -> Result.success(prices(call.ids)) }
    leave()
    open(deck)
    swipe { swipeLeft() }
    waitUntilExactlyOneExists(hasText("Refresh prices · 1 credit"), ROW_TIMEOUT)
    api.calls.clear()

    tap("Refresh prices · 1 credit")

    waitUntil(timeoutMillis = ROW_TIMEOUT) { api.calls.size == 1 }
    assertThat(api.forgotten.size).isEqualTo(0)
  }

  @Test
  fun aRelatedRowThatFailedIsSentAgainByATap() = requestsTest {
    api.remembersFailures = true
    api.onSearchCards = { Result.failure(IllegalStateException("500")) }
    open(tapped)
    load()
    waitUntilExactlyOneExists(hasText("Could not load. Try again later."), ROW_TIMEOUT)
    assertThat(api.forgotten.size).isEqualTo(0)
    load()
    waitUntil(timeoutMillis = ROW_TIMEOUT) { searches() == 2 }
    assertThat(api.forgotten.size).isEqualTo(1)

    // Without the failure, but with the same offer
    leave()
    open(tappedElsewhere)
    assertOffers(2)
    assertThat(searches()).isEqualTo(2)
    api.onSearchCards = { Result.success(page(listOf("base1-90"))) }
    load()
    awaitFoundCard()
    assertThat(searches()).isEqualTo(3)
  }

  // endregion

  // region A request that the user leaves

  @Test
  fun aRetryOfAMissingCardIsSentOnceEvenIfTheUserLeaves() = CatalogMode.entries.forEach { mode ->
    api.calls.clear()
    requestsTest(mode) {
      api.onGetCards = { call -> Result.success(CardBatchDto(emptyList(), missing = call.ids)) }
      api.onGetPrices = { call -> Result.success(PricesDto(emptyMap(), missing = call.ids)) }
      open(tapped)
      onNodeWithText("This card was not found on Scrydex.").assertExists()
      // The searches of the related rows are not to be counted below
      if (mode == CatalogMode.Backend) awaitFoundCard(rows = 2)
      api.calls.clear()
      val gate = CompletableDeferred<Unit>()
      api.onGetCards = { call ->
        gate.await()
        Result.success(CardBatchDto(call.ids.map { dto(it, isPriced = true) }))
      }
      api.onGetPrices = { call ->
        gate.await()
        Result.success(prices(call.ids))
      }

      tap(if (mode == CatalogMode.Direct) "Retry · 1 credit" else "Retry")
      leave()
      open(tapped)
      gate.complete(Unit)
      waitForIdle()

      waitUntilExactlyOneExists(hasText("Near Mint · Market price"))
      assertThat(api.calls.size).isEqualTo(1)
    }
  }

  @Test
  fun aFetchThatFailedWhileTheUserWasAwayIsNotRepeated() = requestsTest {
    val gate = CompletableDeferred<Unit>()
    api.onGetCards = { call ->
      gate.await()
      Result.failure(IllegalStateException("${call.ids}"))
    }
    api.onGetPrices = { call ->
      gate.await()
      Result.failure(IllegalStateException("${call.ids}"))
    }
    open(tapped)
    assertThat(api.calls.size).isEqualTo(1)

    leave()
    gate.complete(Unit)
    waitForIdle()
    open(tapped)

    onNodeWithText("Retry · 1 credit").assertExists()
    assertThat(api.calls.size).isEqualTo(1)
  }

  // endregion

  private fun CardDto.evolvingFromNothing() =
    copy(attributes = (attributes as CardAttributesDto.Pokemon).copy(evolvesFrom = emptyList(), native = null))

  private fun searches() = api.calls.count { it is FakeCatalogApi.Call.SearchCards }

  private fun page(ids: List<String>) = CatalogFixtures.CardsPage.value.copy(
    items = ids.map { dto(it, isPriced = true) },
    count = ids.size,
    totalCount = ids.size,
  )

  private fun offers() = hasContentDescription("Load ", substring = true)

  private fun ComposeUiTest.assertOffers(count: Int) = onAllNodes(offers()).assertCountEquals(count)

  /** Taps the first offer. */
  private fun ComposeUiTest.load() {
    onAllNodes(offers()).onFirst().performScrollTo().performClick()
    waitForIdle()
  }

  /**
   * Waits until [rows] related rows show the card that every search finds. A row's pages are cached on
   * `Dispatchers.Default` (see `rememberRetainedPagingItems`), which [waitForIdle] does not wait for.
   */
  private fun ComposeUiTest.awaitFoundCard(rows: Int = 1) =
    waitUntilNodeCount(hasContentDescription("Card 90"), rows, ROW_TIMEOUT)

  /** The deck is in the order of these. */
  private fun nameOf(id: String) = "Card ${id.removePrefix("base1-").padStart(2, '0')}"

  private fun dto(id: String, isPriced: Boolean): CardDto = CatalogFixtures.CardsPage.value.items.first().copy(
    id = id,
    name = nameOf(id),
    number = id.removePrefix("base1-"),
    images = emptyList(),
    variants = listOf(
      VariantDto(
        name = "normal",
        rawPrices = if (isPriced) listOf(NearMint) else null,
        pricesFetchedAt = time.nowInstant().takeIf { isPriced },
      ),
    ),
  )

  private fun prices(ids: List<String>) = PricesDto(
    ids.associateWith { mapOf("normal" to VariantPricesDto(listOf(NearMint), emptyList(), time.nowInstant())) },
  )

  /** Runs [block] with the cards stored without prices. */
  private fun requestsTest(
    mode: CatalogMode = CatalogMode.Direct,
    source: CatalogSource = if (mode == CatalogMode.Direct) CatalogSource.Direct else CatalogSource.Open,
    storesPrices: Boolean = false,
    block: ComposeUiTest.() -> Unit,
  ) =
    withTestCatalog { dao ->
      shown = null
      val scope = CoroutineScope(Dispatchers.Unconfined)
      val repository = StoreCatalogCardRepository(api, dao, mode, time, scope)
      val status = catalogStatusPresenter(mode, credentials, usage, time, source, chargedFailures = api)
      val games = GameDefinitions(mapOf(Game.Pokemon to PokemonGameDefinition))
      val favorites = FakeFavoriteRepository()
      val packs = FakeUserBoosterPackRepository()
      val prices = CardPricesPresenter(repository, mode, status, time)
      val circuit = Circuit.Builder()
        .addPresenterFactory { screen, navigator, _ ->
          when (screen) {
            is CardDetailPagerScreen ->
              CardDetailPagerPresenter(navigator, screen, repository, favorites, decks, packs, games, status)
            is CardDetailScreen -> CardDetailPresenter(
              navigator = navigator,
              screen = screen,
              catalogCardRepository = repository,
              userCardRepository = userCards,
              favoriteRepository = favorites,
              deckRepository = decks,
              boosterPackRepository = packs,
              collectionRepository = FakeUserCollectionRepository(),
              gameDefinitions = games,
              gameSettings = FakeGameSettings(),
              catalogMode = mode,
              pricesPresenter = prices,
            )
            else -> null
          }
        }
        .addUiFactory { screen, _ ->
          when (screen) {
            is CardDetailPagerScreen -> ui<CardDetailPagerUiState> { state, modifier ->
              CardDetailPager(state, modifier)
            }
            is CardDetailScreen -> ui<CardDetailUiState> { state, modifier -> CardDetail(state, modifier) }
            else -> null
          }
        }
        .build()
      runBlocking {
        dao.saveCards(cards.map { dto(it.key.id, isPriced = storesPrices) }.toCatalogCards(time.nowInstant()))
      }
      runComposeUiTest {
        setContent { App(circuit) }
        block()
      }
    }

  /** Keeps what a screen retains while another one is shown, as the back stack does. */
  @Composable
  private fun App(circuit: Circuit) = CompositionLocalProvider(
    LocalGameUis provides mapOf(Game.Pokemon to PokemonGameUi),
  ) {
    val backStack = rememberRetainedStateHolder()
    val saved = rememberSaveableStateHolder()
    DeckBoxTheme(useDarkColors = false) {
      CircuitCompositionLocals(circuit) {
        ContentWithOverlays {
          Surface(Modifier.size(400.dp, 1600.dp)) {
            when (val screen = shown) {
              null -> Text("Another screen")
              else -> saved.SaveableStateProvider("$screen") {
                backStack.RetainedStateProvider("$screen") { CircuitContent(screen, navigator = Navigator.NoOp) }
              }
            }
          }
        }
      }
    }
  }

  private fun ComposeUiTest.open(screen: Screen) {
    shown = screen
    waitForIdle()
  }

  private fun ComposeUiTest.leave() {
    shown = null
    waitForIdle()
  }

  private fun ComposeUiTest.tap(text: String) {
    onNode(hasText(text)).performScrollTo().performClick()
    waitForIdle()
  }

  private fun ComposeUiTest.swipe(block: TouchInjectionScope.() -> Unit) {
    onRoot().performTouchInput(block)
    waitForIdle()
  }

  private companion object {
    /** In milliseconds. Long, because a CI runner can be busy. */
    const val ROW_TIMEOUT = 10_000L

    val NearMint = RawPriceDto("NM", low = null, market = 1.5, currency = "USD")
  }
}
