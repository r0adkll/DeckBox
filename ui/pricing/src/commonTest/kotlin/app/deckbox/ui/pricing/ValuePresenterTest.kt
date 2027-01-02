package app.deckbox.ui.pricing

import app.cash.turbine.ReceiveTurbine
import app.deckbox.common.compose.widgets.CatalogNotice
import app.deckbox.common.compose.widgets.CatalogStatusPresenter
import app.deckbox.common.test.catalog.FakeCatalogConnection
import app.deckbox.common.test.time.FakeFatherTime
import app.deckbox.common.test.turbine.awaitSettledItem
import app.deckbox.core.catalog.CatalogAccess
import app.deckbox.core.catalog.CatalogMode
import app.deckbox.core.catalog.isAskedByUser
import app.deckbox.core.pricing.Money
import app.deckbox.core.pricing.PriceRefresh
import app.deckbox.core.pricing.Subtotal
import app.deckbox.core.pricing.Valuation
import app.deckbox.network.test.FakeCatalogApi
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isNull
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

  private val api = FakeCatalogApi()
  private val cards = FakeValuedCards()
  private val connection = FakeCatalogConnection()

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
  fun aTapInDirectModeForgetsTheFailureThatIsShown() {
    val failure = Exception("500")
    val asked = mutableListOf<Boolean>()
    cards.value.value = NotLoaded
    cards.priceRefresh.value = PriceRefresh.OnRequest(credits = 1)
    cards.onRefresh = {
      asked += isAskedByUser()
      Result.failure(failure)
    }
    present(CatalogMode.Direct) { scope ->
      awaitSettledItem(scope).onRefresh()
      val failed = awaitSettledItem(scope)
      assertThat(api.forgotten).isEmpty()

      failed.onRefresh()
      scope.runCurrent()
      assertThat(api.forgotten).containsExactly(failure)
    }
    assertThat(asked).containsExactly(true, true)
  }

  @Test
  fun whatBackendModeFetchesByItselfIsNotAskedFor() {
    val asked = mutableListOf<Boolean>()
    cards.value.value = NotLoaded
    cards.priceRefresh.value = PriceRefresh.Automatic
    cards.onRefresh = {
      asked += isAskedByUser()
      cards.store(Priced)
    }
    present(CatalogMode.Backend) { awaitSettledItem(it) }
    assertThat(asked).containsExactly(false)
  }

  @Test
  fun aRefreshThatRunsAtTheLimitStillFinishes() {
    cards.value.value = NotLoaded
    cards.priceRefresh.value = PriceRefresh.OnRequest(credits = 1)
    val answer = CompletableDeferred<Unit>()
    cards.onRefresh = {
      answer.await()
      cards.store(Priced)
    }
    present(CatalogMode.Direct) { scope ->
      awaitSettledItem(scope).onRefresh()
      awaitSettledItem(scope)
      // Its own credits reach the limit
      connection.access = CatalogAccess.LimitReached
      assertThat(awaitSettledItem(scope).state)
        .isEqualTo(ValueState(NotLoaded, RefreshState.Running, RefreshOffer.LimitReached(1)))

      answer.complete(Unit)
      assertThat(awaitSettledItem(scope).state).isEqualTo(ValueState(Priced))
    }
    assertThat(cards.refreshes).isEqualTo(1)
  }

  //endregion
  //region The catalog cannot be asked

  @Test
  fun whileTheCatalogIsBlockedNothingIsSent() = CatalogMode.entries.forEach { mode ->
    for ((access, notice) in Blocked) {
      for (stored in listOf(Stale, PartlyLoaded, NotLoaded)) {
        connection.access = access
        cards.value.value = stored
        cards.priceRefresh.value = mode.priceRefresh
        present(mode) { scope ->
          val blocked = awaitSettledItem(scope)
          assertThat(blocked.catalog.blocked).isEqualTo(notice)
          assertThat(blocked.state.valuation).isEqualTo(stored)
          assertThat(blocked.state.refresh).isEqualTo(RefreshState.Idle)
          blocked.onRefresh()
          scope.advanceTimeBy(60.minutes)
          scope.runCurrent()
        }
        assertThat(cards.refreshes).isEqualTo(0)
      }
    }
  }

  @Test
  fun eachReasonHasItsOffer() {
    val offers = mapOf(
      CatalogAccess.Allowed to RefreshOffer.Offered(1),
      CatalogAccess.LimitReached to RefreshOffer.LimitReached(1),
      CatalogAccess.NoKey to RefreshOffer.NoKey,
      CatalogAccess.NotInBuild to RefreshOffer.NoKey,
    )
    cards.value.value = Stale
    cards.priceRefresh.value = PriceRefresh.OnRequest(credits = 1)
    for ((access, offer) in offers) {
      connection.access = access
      present(CatalogMode.Direct) { assertThat(awaitSettledItem(it).state.offer).isEqualTo(offer) }
    }
  }

  @Test
  fun inDirectModeAnUnblockedCatalogIsOfferedAndNotAsked() = Blocked.keys.forEach { access ->
    connection.access = access
    cards.value.value = PartlyLoaded
    cards.priceRefresh.value = PriceRefresh.OnRequest(credits = 1)
    present(CatalogMode.Direct) { scope ->
      awaitSettledItem(scope)
      connection.access = CatalogAccess.Allowed
      val offered = awaitSettledItem(scope)
      assertThat(offered.catalog.blocked).isNull()
      assertThat(offered.state).isEqualTo(ValueState(PartlyLoaded, RefreshState.Idle, RefreshOffer.Offered(1)))
    }
    assertThat(cards.refreshes).isEqualTo(0)
  }

  @Test
  fun inBackendModeAnUnblockedCatalogIsAskedOnce() {
    connection.access = CatalogAccess.NotInBuild
    cards.value.value = NotLoaded
    cards.priceRefresh.value = PriceRefresh.Automatic
    cards.onRefresh = { cards.store(Priced) }
    present(CatalogMode.Backend) { scope ->
      awaitSettledItem(scope)
      connection.access = CatalogAccess.Allowed
      assertThat(awaitSettledItem(scope).state).isEqualTo(ValueState(Priced))
    }
    assertThat(cards.refreshes).isEqualTo(1)
  }

  /** A notice takes the place of a deck of only missing cards, so the summary has to know of it. */
  @Test
  fun noKeyIsSaidEvenWhereNothingWantsARefresh() {
    connection.access = CatalogAccess.NoKey
    cards.value.value = valuation(missing = 4)
    present(CatalogMode.Direct) {
      assertThat(awaitSettledItem(it).state.offer).isEqualTo(RefreshOffer.NoKey)
    }
  }

  /** Until what is stored is known, a notice would only flash. */
  @Test
  fun aBlockedCatalogIsNotOfferedBeforeTheValueIsKnown() = Blocked.keys.forEach { access ->
    connection.access = access
    cards.value.value = null
    present(CatalogMode.Direct) {
      assertThat(awaitSettledItem(it).state).isEqualTo(ValueState(null))
    }
  }

  //endregion

  private fun present(
    mode: CatalogMode,
    assertions: suspend ReceiveTurbine<PresentedValue>.(TestScope) -> Unit,
  ) = runTest {
    val presenter = ValuePresenter(CatalogStatusPresenter(connection, mode, FakeFatherTime(), api))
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

    val Blocked = mapOf(
      CatalogAccess.NotInBuild to CatalogNotice.NotInBuild,
      CatalogAccess.NoKey to CatalogNotice.NoKey,
      CatalogAccess.LimitReached to CatalogNotice.LimitReached,
    )

    /** What the repositories say of old prices. */
    val CatalogMode.priceRefresh: PriceRefresh
      get() = if (this == CatalogMode.Backend) PriceRefresh.Automatic else PriceRefresh.OnRequest(credits = 1)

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
