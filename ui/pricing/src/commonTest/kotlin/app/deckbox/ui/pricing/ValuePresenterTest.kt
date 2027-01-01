package app.deckbox.ui.pricing

import app.cash.turbine.ReceiveTurbine
import app.deckbox.common.test.turbine.awaitSettledItem
import app.deckbox.core.catalog.CatalogMode
import app.deckbox.core.pricing.Money
import app.deckbox.core.pricing.PriceRefresh
import app.deckbox.core.pricing.Subtotal
import app.deckbox.core.pricing.Valuation
import app.deckbox.network.direct.KeyCheck
import app.deckbox.network.direct.ScrydexKeyState
import app.deckbox.network.direct.SecretStorageKind
import app.deckbox.network.test.FakeDirectModeUsage
import app.deckbox.network.test.FakeScrydexCredentialStore
import assertk.assertThat
import assertk.assertions.isEqualTo
import com.slack.circuit.test.presenterTestOf
import kotlin.test.Test
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest

/** Design 0004, section 3 and Appendix B, and how often each mode asks for prices. */
@OptIn(ExperimentalCoroutinesApi::class)
class ValuePresenterTest {

  private val cards = FakeValuedCards()
  private val keys = FakeScrydexCredentialStore().apply { setState(SavedKey) }
  private val usage = FakeDirectModeUsage()

  //region Both modes

  @Test
  fun nothingIsKnownFirst() = CatalogMode.entries.forEach { mode ->
    cards.value.value = null
    present(mode) {
      assertThat(awaitSettledItem(it).state).isEqualTo(ValueState(null))
    }
  }

  @Test
  fun freshPricesAreShownWithoutARequest() = CatalogMode.entries.forEach { mode ->
    cards.value.value = Priced
    present(mode) {
      assertThat(awaitSettledItem(it).state).isEqualTo(ValueState(Priced))
    }
    assertThat(cards.refreshes).isEqualTo(0)
  }

  /** The flag stays while the catalog has cards that it reported missing, and no button or skeleton may follow. */
  @Test
  fun cardsReportedMissingAskForNothing() = CatalogMode.entries.forEach { mode ->
    cards.value.value = valuation(missing = 4)
    present(mode) {
      assertThat(awaitSettledItem(it).state).isEqualTo(ValueState(valuation(missing = 4)))
    }
    assertThat(cards.refreshes).isEqualTo(0)
  }

  @Test
  fun aValueThatCannotBeReadIsReadAgainOnRetryWithoutARequest() = CatalogMode.entries.forEach { mode ->
    cards.value.value = Priced
    cards.isBroken = true
    present(mode) {
      val failed = awaitSettledItem(it)
      assertThat(failed.state).isEqualTo(ValueState(null, RefreshState.Failed))

      cards.isBroken = false
      failed.onRefresh()
      assertThat(awaitSettledItem(it).state).isEqualTo(ValueState(Priced))
    }
    assertThat(cards.refreshes).isEqualTo(0)
  }

  //endregion
  //region Backend mode

  @Test
  fun backendModeRefreshesOnceByItself() {
    cards.value.value = NotLoaded
    cards.priceRefresh.value = PriceRefresh.Automatic
    val answer = CompletableDeferred<Unit>()
    cards.onRefresh = {
      answer.await()
      cards.store(Priced)
    }
    present(CatalogMode.Backend) { scope ->
      assertThat(awaitSettledItem(scope).state).isEqualTo(ValueState(NotLoaded, RefreshState.Running))

      answer.complete(Unit)
      assertThat(awaitSettledItem(scope).state).isEqualTo(ValueState(Priced))

      // Such as a day later, with the builder still open
      cards.priceRefresh.value = PriceRefresh.Automatic
      scope.advanceTimeBy(60.minutes)
      scope.runCurrent()
      assertThat(cards.refreshes).isEqualTo(1)
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun backendModeWaitsForTheFirstCardsOfANewDeck() {
    cards.value.value = valuation()
    present(CatalogMode.Backend) { scope ->
      assertThat(awaitSettledItem(scope).state).isEqualTo(ValueState(valuation()))
      assertThat(cards.refreshes).isEqualTo(0)

      cards.onRefresh = { cards.store(Priced) }
      cards.value.value = NotLoaded
      cards.priceRefresh.value = PriceRefresh.Automatic
      assertThat(awaitSettledItem(scope).state).isEqualTo(ValueState(Priced))
    }
    assertThat(cards.refreshes).isEqualTo(1)
  }

  @Test
  fun backendModeOffersARetryAfterAFailureAndDoesNotRepeatItByItself() {
    cards.value.value = NotLoaded
    cards.priceRefresh.value = PriceRefresh.Automatic
    cards.onRefresh = { Result.failure(Exception("offline")) }
    present(CatalogMode.Backend) { scope ->
      val failed = awaitSettledItem(scope)
      assertThat(failed.state).isEqualTo(ValueState(NotLoaded, RefreshState.Failed))
      assertThat(cards.refreshes).isEqualTo(1)

      cards.onRefresh = { cards.store(Priced) }
      failed.onRefresh()
      assertThat(awaitSettledItem(scope).state).isEqualTo(ValueState(Priced))
      assertThat(cards.refreshes).isEqualTo(2)
    }
  }

  @Test
  fun anExceptionWhileRefreshingIsAFailure() {
    cards.value.value = NotLoaded
    cards.priceRefresh.value = PriceRefresh.Automatic
    cards.onRefresh = { error("no database") }
    present(CatalogMode.Backend) {
      assertThat(awaitSettledItem(it).state).isEqualTo(ValueState(NotLoaded, RefreshState.Failed))
    }
  }

  /** Nothing else would load it while the builder is open, and with no price at all it would stay a skeleton. */
  @Test
  fun aCardAddedAfterTheRefreshCanBeLoadedWithRetry() {
    cards.value.value = NotLoaded
    cards.priceRefresh.value = PriceRefresh.Automatic
    cards.onRefresh = { cards.store(Priced) }
    present(CatalogMode.Backend) { scope ->
      assertThat(awaitSettledItem(scope).state).isEqualTo(ValueState(Priced))

      cards.value.value = NotLoaded
      cards.priceRefresh.value = PriceRefresh.Automatic
      val added = awaitSettledItem(scope)
      assertThat(added.state).isEqualTo(ValueState(NotLoaded, RefreshState.Failed))
      assertThat(cards.refreshes).isEqualTo(1)

      added.onRefresh()
      assertThat(awaitSettledItem(scope).state).isEqualTo(ValueState(Priced))
      assertThat(cards.refreshes).isEqualTo(2)
    }
  }

  /** The stored prices reach the screen after the call returns, and in between nothing has failed. */
  @Test
  fun aRefreshRunsUntilItsPricesArrive() {
    cards.value.value = NotLoaded
    cards.priceRefresh.value = PriceRefresh.Automatic
    present(CatalogMode.Backend) { scope ->
      scope.runCurrent()
      assertThat(cards.refreshes).isEqualTo(1)
      assertThat(expectMostRecentItem().state.refresh).isEqualTo(RefreshState.Running)

      cards.store(Priced)
      assertThat(awaitSettledItem(scope).state).isEqualTo(ValueState(Priced))
    }
  }

  @Test
  fun backendModeNeedsNoKeyAndHasNoLimit() {
    keys.setState(ScrydexKeyState.NoKey)
    usage.spentToday = 1_000
    cards.value.value = Stale
    cards.priceRefresh.value = PriceRefresh.Automatic
    cards.onRefresh = { cards.store(Priced) }
    present(CatalogMode.Backend) {
      assertThat(awaitSettledItem(it).state).isEqualTo(ValueState(Priced))
    }
    assertThat(cards.refreshes).isEqualTo(1)
  }

  //endregion
  //region Direct mode

  @Test
  fun directModeRefreshesNothingByItself() = listOf(Stale, PartlyLoaded, NotLoaded).forEach { stored ->
    cards.value.value = stored
    cards.priceRefresh.value = PriceRefresh.OnRequest(credits = 2)
    present(CatalogMode.Direct) { scope ->
      assertThat(awaitSettledItem(scope).state)
        .isEqualTo(ValueState(stored, RefreshState.Idle, RefreshOffer.Offered(credits = 2)))

      scope.advanceTimeBy(60.minutes)
      scope.runCurrent()
      expectNoEvents()
    }
    assertThat(cards.refreshes).isEqualTo(0)
  }

  @Test
  fun directModeRefreshesOnceForATap() {
    cards.value.value = Stale
    cards.priceRefresh.value = PriceRefresh.OnRequest(credits = 1)
    val answer = CompletableDeferred<Unit>()
    cards.onRefresh = {
      answer.await()
      cards.store(Priced)
    }
    present(CatalogMode.Direct) { scope ->
      val offered = awaitSettledItem(scope)
      offered.onRefresh()
      offered.onRefresh()
      val running = awaitSettledItem(scope)
      assertThat(running.state).isEqualTo(ValueState(Stale, RefreshState.Running, RefreshOffer.Offered(1)))
      running.onRefresh()

      answer.complete(Unit)
      assertThat(awaitSettledItem(scope).state).isEqualTo(ValueState(Priced))
    }
    assertThat(cards.refreshes).isEqualTo(1)
  }

  @Test
  fun aFailureInDirectModeKeepsTheOffer() {
    cards.value.value = NotLoaded
    cards.priceRefresh.value = PriceRefresh.OnRequest(credits = 1)
    cards.onRefresh = { Result.failure(Exception("offline")) }
    present(CatalogMode.Direct) { scope ->
      awaitSettledItem(scope).onRefresh()
      assertThat(awaitSettledItem(scope).state)
        .isEqualTo(ValueState(NotLoaded, RefreshState.Failed, RefreshOffer.Offered(1)))
    }
    assertThat(cards.refreshes).isEqualTo(1)
  }

  @Test
  fun withoutAKeyNothingIsOfferedOrSentUntilOneIsSaved() {
    keys.setState(ScrydexKeyState.NoKey)
    cards.value.value = PartlyLoaded
    cards.priceRefresh.value = PriceRefresh.OnRequest(credits = 1)
    present(CatalogMode.Direct) { scope ->
      val withoutKey = awaitSettledItem(scope)
      assertThat(withoutKey.state).isEqualTo(ValueState(PartlyLoaded, RefreshState.Idle, RefreshOffer.NoKey))
      withoutKey.onRefresh()
      scope.runCurrent()
      assertThat(cards.refreshes).isEqualTo(0)

      keys.setState(SavedKey)
      assertThat(awaitSettledItem(scope).state)
        .isEqualTo(ValueState(PartlyLoaded, RefreshState.Idle, RefreshOffer.Offered(1)))
    }
    assertThat(cards.refreshes).isEqualTo(0)
  }

  /** Design 0004, amendment 3. Stored prices stay, and nothing is sent. */
  @Test
  fun aKeyThatCannotBeReadCountsAsNoKey() {
    keys.setState(ScrydexKeyState.Unreadable(SecretStorageKind.ThisRunOnly, canRetry = true))
    cards.value.value = Stale
    cards.priceRefresh.value = PriceRefresh.OnRequest(credits = 1)
    present(CatalogMode.Direct) { scope ->
      val state = awaitSettledItem(scope)
      assertThat(state.state).isEqualTo(ValueState(Stale, RefreshState.Idle, RefreshOffer.NoKey))
      state.onRefresh()
      scope.runCurrent()
    }
    assertThat(cards.refreshes).isEqualTo(0)
  }

  /** "Connect Scrydex" takes the place of a deck of only missing cards, so the summary has to know of it. */
  @Test
  fun noKeyIsSaidEvenWhereNothingWantsARefresh() {
    keys.setState(ScrydexKeyState.NoKey)
    cards.value.value = valuation(missing = 4)
    present(CatalogMode.Direct) {
      assertThat(awaitSettledItem(it).state.offer).isEqualTo(RefreshOffer.NoKey)
    }
  }

  @Test
  fun atTheDailyLimitNothingIsSentUntilItIsRaised() {
    usage.spentToday = 150
    cards.value.value = Stale
    cards.priceRefresh.value = PriceRefresh.OnRequest(credits = 1)
    present(CatalogMode.Direct) { scope ->
      val limited = awaitSettledItem(scope)
      assertThat(limited.state).isEqualTo(ValueState(Stale, RefreshState.Idle, RefreshOffer.LimitReached(1)))
      limited.onRefresh()
      scope.runCurrent()
      assertThat(cards.refreshes).isEqualTo(0)

      usage.dailyCreditLimit = 200
      assertThat(awaitSettledItem(scope).state.offer).isEqualTo(RefreshOffer.Offered(1))
    }
  }

  //endregion

  private fun present(
    mode: CatalogMode,
    assertions: suspend ReceiveTurbine<PresentedValue>.(TestScope) -> Unit,
  ) = runTest {
    val presenter = ValuePresenter(mode, keys, usage)
    presenterTestOf({ presenter.present(cards) }) {
      assertions(this@runTest)
      cancelAndIgnoreRemainingEvents()
    }
  }

  private class FakeValuedCards : ValuedCards {
    val value = MutableStateFlow<Valuation?>(null)
    val priceRefresh = MutableStateFlow<PriceRefresh>(PriceRefresh.None)
    var isBroken = false
    var onRefresh: suspend () -> Result<Unit> = { Result.success(Unit) }
    var refreshes = 0
      private set

    fun store(valuation: Valuation): Result<Unit> {
      value.value = valuation
      priceRefresh.value = PriceRefresh.None
      return Result.success(Unit)
    }

    override fun observeValue(): Flow<Valuation> =
      value.filterNotNull().map { if (isBroken) error("no database") else it }

    override fun observePriceRefresh(): Flow<PriceRefresh> = priceRefresh

    override suspend fun refreshPrices(): Result<Unit> {
      refreshes++
      return onRefresh()
    }
  }

  private companion object {
    val CheckedAt = Instant.parse("2026-12-21T09:30:00Z")
    val SavedKey = ScrydexKeyState.Saved("4f2a", KeyCheck.NotChecked, SecretStorageKind.ThisRunOnly)

    val Priced = valuation(priced = 4)
    val Stale = Priced.copy(stalePrices = 4)
    val PartlyLoaded = valuation(priced = 3, notLoaded = 1)
    val NotLoaded = valuation(notLoaded = 4)

    fun valuation(priced: Int = 0, notLoaded: Int = 0, missing: Int = 0) = Valuation(
      subtotals = listOf(Subtotal(Money(100L * priced, "USD"), priced)).filter { priced > 0 },
      pricedCards = priced,
      unpricedCards = 0,
      notLoadedCards = notLoaded,
      missingCards = missing,
      stalePrices = 0,
      oldestPriceAt = CheckedAt.takeIf { priced > 0 },
    )
  }
}
