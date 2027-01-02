package app.deckbox.ui.decks.builder

import app.cash.turbine.ReceiveTurbine
import app.deckbox.backend.contract.CardBatchDto
import app.deckbox.backend.contract.CardDto
import app.deckbox.backend.contract.PricesDto
import app.deckbox.backend.contract.RawPriceDto
import app.deckbox.backend.contract.VariantDto
import app.deckbox.backend.contract.VariantPricesDto
import app.deckbox.common.compose.widgets.CatalogNotice
import app.deckbox.common.compose.widgets.CatalogStatusPresenter
import app.deckbox.common.test.catalog.FakeCatalogConnection
import app.deckbox.common.test.db.TestDatabases
import app.deckbox.common.test.db.testDatabases
import app.deckbox.common.test.time.FakeFatherTime
import app.deckbox.common.test.turbine.awaitSettledItem
import app.deckbox.core.cards.stack
import app.deckbox.core.catalog.CatalogAccess
import app.deckbox.core.catalog.CatalogMode
import app.deckbox.core.games.Game
import app.deckbox.core.pricing.Money
import app.deckbox.core.pricing.Subtotal
import app.deckbox.core.time.nowInstant
import app.deckbox.db.mapping.toCard
import app.deckbox.db.mapping.toCatalogCards
import app.deckbox.decks.impl.user.DatabaseUserDeckRepository
import app.deckbox.decks.impl.user.DeckChecks
import app.deckbox.features.boosterpacks.test.user.FakeUserBoosterPackRepository
import app.deckbox.features.cards.impl.catalog.StoreCatalogCardRepository
import app.deckbox.features.cards.test.user.FakeUserCardRepository
import app.deckbox.features.decks.api.screen.DeckBuilderScreen
import app.deckbox.games.api.GameDefinitions
import app.deckbox.games.pokemon.impl.PokemonGameDefinition
import app.deckbox.network.test.CatalogFixtures
import app.deckbox.network.test.FakeCatalogApi
import app.deckbox.network.test.FakeCatalogApi.Call
import app.deckbox.ui.pricing.RefreshOffer
import app.deckbox.ui.pricing.RefreshState
import app.deckbox.ui.pricing.ValuePresenter
import assertk.assertThat
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import com.slack.circuit.test.FakeNavigator
import com.slack.circuit.test.test
import kotlin.test.Test
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent

/** The requests that the builder makes in each mode, over both real databases and the real repositories. */
@OptIn(ExperimentalCoroutinesApi::class)
class DeckBuilderPricesTest {

  private val api = FakeCatalogApi()
  private val time = FakeFatherTime()
  private val connection = FakeCatalogConnection()
  private val now get() = time.nowInstant()

  private val cheap = card("base1-1", "en")
  private val dear = card("base1-2", "en")
  private val japanese = card("sv3_ja-3", "ja")

  @Test
  fun freshPricesMakeNoRequestInEitherMode() = CatalogMode.entries.forEach { mode ->
    pricesTest(mode, storedAge = 2.hours) {
      present {
        awaitSettledItem(it).value.let { value ->
          assertThat(value.valuation?.subtotals)
            .isEqualTo(listOf(Subtotal(Money(600, "USD"), 3), Subtotal(Money(1_200, "JPY"), 1)))
          assertThat(value.refresh).isEqualTo(RefreshState.Idle)
          assertThat(value.offer).isEqualTo(RefreshOffer.None)
        }
      }
      assertThat(api.calls).isEmpty()
    }
  }

  @Test
  fun backendModeRefreshesOldPricesOnceEachTimeItIsOpened() = pricesTest(CatalogMode.Backend, storedAge = 3.days) {
    answerPrices()
    present {
      assertThat(awaitSettledItem(it).value.valuation?.subtotals)
        .isEqualTo(listOf(Subtotal(Money(900, "USD"), 3), Subtotal(Money(300, "JPY"), 1)))
    }
    val once = listOf(
      Call.GetPrices(Game.Pokemon, "en", listOf("base1-1", "base1-2")),
      Call.GetPrices(Game.Pokemon, "ja", listOf("sv3_ja-3")),
    )
    assertThat(api.calls).isEqualTo(once)

    // They are fresh now
    present { awaitSettledItem(it) }
    assertThat(api.calls).isEqualTo(once)
  }

  @Test
  fun backendModeAsksOnceForACardThatTheCatalogDoesNotHave() = pricesTest(CatalogMode.Backend, storedAge = null) {
    api.onGetCards = { Result.success(CardBatchDto(items = emptyList(), missing = it.ids)) }
    repeat(3) {
      present { scope -> assertThat(awaitSettledItem(scope).value.valuation?.missingCards).isEqualTo(4) }
    }
    // One for each language
    assertThat(api.calls.size).isEqualTo(2)
  }

  @Test
  fun directModeSendsNothingUntilTheButtonIsPressed() = pricesTest(CatalogMode.Direct, storedAge = 300.days) {
    answerPrices()
    repeat(3) {
      present { scope ->
        awaitSettledItem(scope).value.let { value ->
          assertThat(value.valuation?.stalePrices).isEqualTo(4)
          // One for each language
          assertThat(value.offer).isEqualTo(RefreshOffer.Offered(credits = 2))
        }
      }
    }
    assertThat(api.calls).isEmpty()

    present { scope ->
      awaitSettledItem(scope).eventSink(DeckBuilderUiEvent.RefreshValue)
      awaitSettledItem(scope).value.let { value ->
        assertThat(value.valuation?.stalePrices).isEqualTo(0)
        assertThat(value.offer).isEqualTo(RefreshOffer.None)
      }
    }
    assertThat(api.calls.size).isEqualTo(2)
  }

  @Test
  fun directModeLoadsNothingByItselfEither() = pricesTest(CatalogMode.Direct, storedAge = null) {
    present { scope ->
      awaitSettledItem(scope).value.let { value ->
        assertThat(value.valuation?.notLoadedCards).isEqualTo(4)
        assertThat(value.refresh).isEqualTo(RefreshState.Idle)
        assertThat(value.offer).isEqualTo(RefreshOffer.Offered(credits = 2))
      }
    }
    assertThat(api.calls).isEmpty()
  }

  /** The request for the Japanese card is not made, because the one before it failed. */
  @Test
  fun aRefreshThatFailedAndWasPaidForIsSentAgainOnlyByATap() = pricesTest(CatalogMode.Direct, storedAge = 300.days) {
    api.remembersFailures = true
    api.onGetPrices = { Result.failure(IllegalStateException("500")) }
    present { scope ->
      awaitSettledItem(scope).eventSink(DeckBuilderUiEvent.RefreshValue)
      assertThat(awaitSettledItem(scope).value.refresh).isEqualTo(RefreshState.Failed)
    }
    assertThat(api.calls.size).isEqualTo(1)

    // Opened again, it does not know of the failure
    present { scope ->
      val offered = awaitSettledItem(scope)
      assertThat(offered.value.refresh).isEqualTo(RefreshState.Idle)
      assertThat(api.calls.size).isEqualTo(1)
      offered.eventSink(DeckBuilderUiEvent.RefreshValue)
      val failed = awaitSettledItem(scope)
      assertThat(api.calls.size).isEqualTo(2)

      answerPrices()
      failed.eventSink(DeckBuilderUiEvent.RetryValue)
      assertThat(awaitSettledItem(scope).value.valuation?.stalePrices).isEqualTo(0)
    }
    assertThat(api.calls.size).isEqualTo(4)
    assertThat(api.forgotten.size).isEqualTo(1)
  }

  /** [api] is not behind the gate that the app has, so a call would be counted here. */
  @Test
  fun aBlockedCatalogIsNotAskedInEitherMode() = CatalogMode.entries.forEach { mode ->
    for ((access, notice) in Blocked) {
      for (storedAge in listOf(null, 300.days)) {
        connection.access = access
        pricesTest(mode, storedAge) {
          present { scope ->
            val state = awaitSettledItem(scope)
            assertThat(state.catalog.blocked).isEqualTo(notice)
            assertThat(state.value.valuation?.notLoadedCards).isEqualTo(if (storedAge == null) 4 else 0)
            assertThat(state.value.refresh).isEqualTo(RefreshState.Idle)
            state.eventSink(DeckBuilderUiEvent.RefreshValue)
            state.eventSink(DeckBuilderUiEvent.RetryValue)
            scope.runCurrent()
          }
        }
        assertThat(api.calls).isEmpty()
      }
    }
  }

  /** @param storedAge of the prices in the catalog, or null if it has none of the cards */
  private fun pricesTest(
    mode: CatalogMode,
    storedAge: Duration?,
    block: suspend Builder.() -> Unit,
  ) = testDatabases { databases ->
    if (storedAge != null) {
      val at = now - storedAge
      val stored = listOf(cheap.priced(1.0, at), dear.priced(4.0, at), japanese.priced(1_200.0, at, "JPY"))
      databases.catalog.saveCards(stored.toCatalogCards(now))
    }
    Builder(mode, databases, scope = this).apply { addCards() }.block()
  }

  /** The builder of a deck with four cards, which can be opened more than once in one run of the app. */
  private inner class Builder(
    mode: CatalogMode,
    private val databases: TestDatabases,
    private val scope: TestScope,
  ) {
    private val catalog = StoreCatalogCardRepository(api, databases.catalog, mode, time, scope)
    private val games = GameDefinitions(mapOf(Game.Pokemon to PokemonGameDefinition))
    private val repository =
      DatabaseUserDeckRepository(databases.userReader, databases.userWriter, catalog, DeckChecks(games), time)
    private val screen = DeckBuilderScreen(repository.createDraft(Game.Pokemon))
    private val valuePresenter = ValuePresenter(CatalogStatusPresenter(connection, mode, time, api))

    suspend fun addCards() {
      val cards = listOf(cheap.toCard().stack(2), dear.toCard().stack(1), japanese.toCard().stack(1))
      repository.addCards(screen.id, cards)
    }

    suspend fun present(assertions: suspend ReceiveTurbine<DeckBuilderUiState>.(TestScope) -> Unit) {
      val presenter = DeckBuilderPresenter(
        navigator = FakeNavigator(screen),
        screen = screen,
        deckRepository = repository,
        boosterPackRepository = FakeUserBoosterPackRepository(),
        catalogCardRepository = catalog,
        userCardRepository = FakeUserCardRepository(),
        games = games,
        dispatcherProvider = databases.dispatchers,
        valuePresenter = valuePresenter,
      )
      presenter.test {
        assertions(scope)
        cancelAndIgnoreRemainingEvents()
      }
    }
  }

  /** Every card costs 3 now. */
  private fun answerPrices() {
    api.onGetPrices = { call ->
      val currency = if (call.language == "ja") "JPY" else "USD"
      val prices =
        VariantPricesDto(listOf(nearMint(if (currency == "JPY") 300.0 else 3.0, currency)), pricesFetchedAt = now)
      Result.success(PricesDto(call.ids.associateWith { mapOf("normal" to prices) }))
    }
  }

  private fun card(id: String, language: String): CardDto = CatalogFixtures.CardsPage.value.items.first().copy(
    id = id,
    language = language,
    variants = listOf(VariantDto(name = "normal")),
  )

  private fun CardDto.priced(market: Double, at: Instant, currency: String = "USD"): CardDto = copy(
    variants = listOf(VariantDto("normal", rawPrices = listOf(nearMint(market, currency)), pricesFetchedAt = at)),
  )

  private fun nearMint(market: Double, currency: String) =
    RawPriceDto("NM", low = null, market = market, currency = currency)

  private companion object {
    val Blocked = mapOf(
      CatalogAccess.NotInBuild to CatalogNotice.NotInBuild,
      CatalogAccess.NoKey to CatalogNotice.NoKey,
      CatalogAccess.LimitReached to CatalogNotice.LimitReached,
    )
  }
}
