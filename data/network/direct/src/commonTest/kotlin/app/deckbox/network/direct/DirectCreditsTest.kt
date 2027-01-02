package app.deckbox.network.direct

import app.deckbox.backend.contract.search.CardQuery
import app.deckbox.backend.scrydex.ScrydexCredits
import app.deckbox.backend.scrydex.ScrydexException
import app.deckbox.backend.scrydex.ScrydexResponse
import app.deckbox.common.test.coroutines.asTestDispatcherProvider
import app.deckbox.common.test.time.FakeFatherTime
import app.deckbox.core.games.Game
import app.deckbox.network.catalog.CatalogApi
import app.deckbox.network.catalog.NoScrydexKeyException
import app.deckbox.network.catalog.RequestRejectedException
import app.deckbox.network.catalog.UnsupportedSearchException
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isInstanceOf
import assertk.assertions.isTrue
import kotlin.test.Test
import kotlin.test.assertFailsWith
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest

/** Design 0002, "How credits are counted" and the two rules after it. */
@OptIn(ExperimentalCoroutinesApi::class)
class DirectCreditsTest {

  private val scrydex = FakeScrydexApi()
  private val ledger = FakeCreditLedger()
  private val charged = ScrydexCredits(cost = 1, remaining = 41)

  // Reserve

  @Test
  fun nothingIsSentAtTheLimit() = test { api ->
    ledger.limit = 0

    assertThat(api.getCard()).failed().isInstanceOf<DailyCreditLimitReachedException>()
    assertThat(api.getExpansions()).failed().isInstanceOf<DailyCreditLimitReachedException>()
    assertThat(scrydex.sent).isEmpty()
  }

  /** The first page is needed to know how many there are. */
  @Test
  fun theOtherPagesAreReservedTogetherOnceTheTotalIsKnown() = test { api ->
    scrydex.answer = { expansionPage(it) }

    api.getExpansions()
    assertThat(ledger.reservations).containsExactly(1, 2)

    api.getExpansions()
    assertThat(ledger.reservations).containsExactly(1, 2, 3)
    assertThat(ledger.spent).isEqualTo(6)
  }

  @Test
  fun aCallThatDoesNotFitSendsNothingAlsoWithCreditsLeft() = test { api ->
    scrydex.answer = { expansionPage(it) }
    api.getExpansions()
    scrydex.sent.clear()
    ledger.limit = ledger.spent + 2

    assertThat(api.getExpansions()).failed().isInstanceOf<DailyCreditLimitReachedException>()
    assertThat(scrydex.sent).isEmpty()
    assertThat(ledger.reserved).isEqualTo(0)
  }

  @Test
  fun aLimitAfterTheFirstPageKeepsIt() = test { api ->
    scrydex.answer = { expansionPage(it) }
    ledger.limit = 2

    assertThat(api.getExpansions()).failed().isInstanceOf<DailyCreditLimitReachedException>()
    assertThat(scrydex.sent).containsExactly("expansions en 1")

    ledger.limit = 3
    assertThat(api.getExpansions().getOrThrow().map { it.id }).containsExactly("zz1", "zz2", "zz3")
    assertThat(scrydex.sent).containsExactly("expansions en 1", "expansions en 2", "expansions en 3")
  }

  // Settle

  @Test
  fun theStatedCostCounts() = test { api ->
    val costs = mapOf(0 to 0, 1 to 1, 4 to 4, null to 1)
    for ((stated, counted) in costs) {
      assertCounts(counted) {
        scrydex.answer = { answerOf(card("zz1-7"), cost = stated) }
        assertThat(api.getCard().isSuccess).isTrue()
      }
    }
  }

  @Test
  fun aFailureCountsWhatItCost() = test { api ->
    val unknown = ScrydexCredits(cost = null, remaining = null)
    val counted = mapOf(
      ScrydexException.NotAccepted(unknown) to 0,
      ScrydexException.NotAccepted(credits = null) to 0,
      ScrydexException.NotAccepted(charged) to 1,
      ScrydexException.CreditCapReached(unknown) to 1,
      ScrydexException.Incomplete(charged.copy(cost = 2), "EOFException") to 2,
      ScrydexException.Unreadable(unknown) to 1,
      ScrydexException.Rejected(charged.copy(cost = 0), status = 500, code = null) to 0,
      ScrydexException.NotFound(charged.copy(cost = 3)) to 3,
      // The request may have been sent
      ScrydexException.NoAnswer("SocketTimeoutException") to 1,
      // Nothing was sent
      ScrydexException.Unreachable("UnknownHostException") to 0,
      ScrydexException.Refused("not a card id") to 0,
      ScrydexException.NoKey() to 0,
    )
    for ((index, entry) in counted.entries.withIndex()) {
      val (error, credits) = entry
      assertCounts(credits, "$error") {
        scrydex.answer = { Result.failure(error) }
        // Each its own card, because some failures are remembered
        assertThat(api.getCard("zz1-$index").isFailure).isTrue()
      }
    }
  }

  @Test
  fun withoutAKeyACallFailsAsItDoesAtTheGate() = test { api ->
    scrydex.answer = { Result.failure(ScrydexException.NoKey()) }

    assertThat(api.getCard()).failed().isInstanceOf<NoScrydexKeyException>()
    assertThat(api.getExpansions()).failed().isInstanceOf<NoScrydexKeyException>()
  }

  @Test
  fun aCancelledRequestCountsAndThoseAfterItDoNot() = test { api ->
    scrydex.answer = { if (it.endsWith("2")) awaitCancellation() else expansionPage(it) }
    val call = launch { api.getExpansions() }
    runCurrent()
    assertThat(ledger.reserved).isEqualTo(2)

    call.cancelAndJoin()

    assertThat(scrydex.sent).containsExactly("expansions en 1", "expansions en 2")
    assertThat(ledger.spent).isEqualTo(2)
    assertThat(ledger.reserved).isEqualTo(0)
  }

  @Test
  fun aCallCancelledBeforeItsRequestCostsNothing() = test { api ->
    val call = launch(start = CoroutineStart.LAZY) { api.getCard() }
    ledger.onReserved = { call.cancel() }

    call.join()

    assertThat(ledger.reservations).containsExactly(1)
    assertThat(scrydex.sent).isEmpty()
    assertThat(ledger.spent).isEqualTo(0)
    assertThat(ledger.reserved).isEqualTo(0)
  }

  /** An error in the client must not lose count of a request that may have been sent. */
  @Test
  fun anythingThrownCounts() = test { api ->
    scrydex.answer = { throw IllegalStateException() }

    assertFailsWith<IllegalStateException> { api.getCard() }

    assertThat(ledger.spent).isEqualTo(1)
    assertThat(ledger.reserved).isEqualTo(0)
  }

  // The pages of a call that failed

  @Test
  fun onlyTheMissingPagesAreAskedForAgain() = test { api ->
    scrydex.answer = { if (it.endsWith("3")) noAnswer() else expansionPage(it) }
    assertThat(api.getExpansions()).failed().isInstanceOf<ScrydexException.NoAnswer>()
    scrydex.sent.clear()
    ledger.reservations.clear()
    scrydex.answer = { expansionPage(it) }

    // One expansion needs the list too
    assertThat(api.getExpansion(Game.Pokemon, "en", "zz1").getOrThrow().id).isEqualTo("zz1")

    assertThat(scrydex.sent).containsExactly("expansions en 3")
    assertThat(ledger.reservations).containsExactly(1)
    assertThat(ledger.spent).isEqualTo(4)
  }

  @Test
  fun thePagesOfEachExpansionAreKeptApart() = test { api ->
    scrydex.answer = { if (it.endsWith("2")) noAnswer() else cardPage(it) }
    api.getExpansionPrices(Game.Pokemon, "en", "zz1")
    api.getExpansionPrices(Game.Pokemon, "en", "zz2")
    scrydex.sent.clear()
    scrydex.answer = { cardPage(it) }

    val prices = api.getExpansionPrices(Game.Pokemon, "en", "zz2").getOrThrow()

    assertThat(prices.cards.keys.toList()).containsExactly("zz2-1", "zz2-2")
    assertThat(scrydex.sent).containsExactly("cards of en zz2 2")
  }

  @Test
  fun aNewTotalStartsOverButKeepsThePageThatHasIt() = test { api ->
    scrydex.answer = { if (it.endsWith("3")) noAnswer() else expansionPage(it, totalCount = 201) }
    api.getExpansions()
    scrydex.sent.clear()
    scrydex.answer = { expansionPage(it, totalCount = 202) }

    assertThat(api.getExpansions().getOrThrow().map { it.id }).containsExactly("zz1", "zz2", "zz3")

    assertThat(scrydex.sent).containsExactly("expansions en 3", "expansions en 1", "expansions en 2")
  }

  @Test
  fun aTotalThatKeepsChangingIsNotPaidForWithoutEnd() = test { api ->
    var total = 201
    scrydex.answer = { expansionPage(it, totalCount = total++) }

    assertThat(api.getExpansions()).failed().isInstanceOf<ScrydexException.Unreadable>()

    assertThat(scrydex.sent.size).isEqualTo(3)
    assertThat(ledger.reserved).isEqualTo(0)
  }

  /** Otherwise a wrong total would be paid for, page after page. */
  @Test
  fun anEmptyPageBeforeTheLastEndsTheCall() = test { api ->
    scrydex.answer = {
      if (it.endsWith("1")) expansionPage(it, totalCount = 901) else answerOf(pageOf<Any>(page = 2, totalCount = 901))
    }

    assertThat(api.getExpansions()).failed().isInstanceOf<ScrydexException.Unreadable>()

    assertThat(scrydex.sent).containsExactly("expansions en 1", "expansions en 2")
    assertThat(ledger.spent).isEqualTo(2)
    assertThat(ledger.reserved).isEqualTo(0)
  }

  @Test
  fun callsThatNeedTheSameListPayForItOnce() = test { api ->
    scrydex.answer = {
      delay(1)
      expansionPage(it, totalCount = 1)
    }

    List(3) { async { api.getExpansion(Game.Pokemon, "en", "zz1") } }.awaitAll()

    assertThat(ledger.spent).isEqualTo(1)
  }

  // Failures that were paid for

  @Test
  fun aFailureThatWasPaidForIsNotRepeated() = test { api ->
    val errors = listOf(405, 500, 503).map { ScrydexException.Rejected(charged, it, code = null) } +
      ScrydexException.NotFound(charged)
    for ((index, error) in errors.withIndex()) {
      scrydex.answer = { Result.failure(error) }
      api.getCard("zz1-$index")
      val spent = ledger.spent
      val sent = scrydex.sent.size

      scrydex.answer = { answerOf(card("zz1-$index")) }
      assertThat(api.getCard("zz1-$index").exceptionOrNull(), "$error").isEqualTo(error)

      assertThat(scrydex.sent.size, "requests after $error").isEqualTo(sent)
      assertThat(ledger.spent, "credits after $error").isEqualTo(spent)
    }
    // Exactly that request
    scrydex.answer = { answerOf(card("zz1-99")) }
    assertThat(api.getCard("zz1-99").isSuccess).isTrue()
  }

  /** No screen offers to repeat it. */
  @Test
  fun anythingElseThatIsRejectedSaysSo() = test { api ->
    scrydex.answer = { Result.failure(ScrydexException.Rejected(charged, status = 400, code = null)) }

    repeat(2) {
      assertThat(api.getCard()).failed().isInstanceOf<RequestRejectedException>()
      assertThat(api.getExpansions()).failed().isInstanceOf<RequestRejectedException>()
    }

    assertThat(scrydex.sent).containsExactly("card zz1-7", "expansions en 1")
  }

  /** The card pager asks for the next page each time the user swipes near the end. */
  @Test
  fun aLaterPageThatWasPaidForIsNotRepeated() = test { api ->
    val paidFor = listOf(400, 500).map { ScrydexException.Rejected(charged, it, code = null) } +
      ScrydexException.NotFound(charged)
    val calls = listOf<suspend (Int) -> Result<*>>(
      { api.searchCards(Game.Pokemon, "en", CardQuery(page = it)) },
      { api.getExpansionCards(Game.Pokemon, "en", "zz1", page = it) },
    )
    for (call in calls) {
      for ((index, error) in paidFor.withIndex()) {
        scrydex.answer = { Result.failure(error) }
        assertCounts(1, "$error") { repeat(3) { assertThat(call(index + 2).isFailure).isTrue() } }
      }
      scrydex.answer = { noAnswer() }
      assertCounts(3, "no answer") { repeat(3) { assertThat(call(9).isFailure).isTrue() } }
    }
  }

  @Test
  fun aFailureThatCanPassIsNotRemembered() = test { api ->
    val errors = listOf(
      ScrydexException.NotAccepted(credits = null),
      ScrydexException.CreditCapReached(charged),
      ScrydexException.Rejected(charged, status = 403, code = null),
      // A redirect, such as that of a network's sign-in page, is no error of Scrydex's
      ScrydexException.Rejected(charged, status = 302, code = null),
      ScrydexException.RateLimited(charged, limit = null, remaining = null, reset = null),
      ScrydexException.NoAnswer("SocketTimeoutException"),
      ScrydexException.Unreachable("UnknownHostException"),
      ScrydexException.NoKey(),
    )
    for (error in errors) {
      scrydex.answer = { Result.failure(error) }
      assertThat(api.getCard().isFailure).isTrue()
      scrydex.answer = { answerOf(card("zz1-7")) }
      assertThat(api.getCard().isSuccess, "$error").isTrue()
    }
  }

  @Test
  fun aCardThatIsNotForTheAppIsNotAskedForAgain() = test { api ->
    scrydex.answer = { answerOf(card("zp1-7", isOnlineOnly = true)) }

    repeat(2) { assertThat(api.getCard("zp1-7")).failed().isInstanceOf<ScrydexException.NotFound>() }

    assertThat(scrydex.sent).containsExactly("card zp1-7")
  }

  @Test
  fun aPageOfTheListThatFailedIsNotRepeatedByAnotherCall() = test { api ->
    val error = ScrydexException.Rejected(charged, status = 500, code = null)
    scrydex.answer = { if (it.endsWith("2")) Result.failure(error) else expansionPage(it) }
    api.getExpansions()
    scrydex.sent.clear()

    assertThat(api.getExpansions().exceptionOrNull()).isEqualTo(error)
    assertThat(api.getExpansion(Game.Pokemon, "en", "zz1").exceptionOrNull()).isEqualTo(error)

    assertThat(scrydex.sent).isEmpty()
    assertThat(ledger.spent).isEqualTo(2)
  }

  @Test
  fun aRejectedSearchSaysThatItCannotBeMade() = test { api ->
    scrydex.answer = { Result.failure(ScrydexException.Rejected(charged, status = 400, code = null)) }

    repeat(2) {
      val result = api.searchCards(Game.Pokemon, "en", CardQuery())
      assertThat(result).failed().isInstanceOf<UnsupportedSearchException>()
    }
    assertThat(api.searchCards(Game.Pokemon, "en", CardQuery(page = 2)).isFailure).isTrue()

    // Another page is another request
    assertThat(scrydex.sent.size).isEqualTo(2)
  }

  private fun test(block: suspend TestScope.(CatalogApi) -> Unit) = runTest {
    block(DirectCatalogApi(scrydex, ledger, FakeFatherTime(), asTestDispatcherProvider()))
  }

  private suspend fun CatalogApi.getCard(id: String = "zz1-7") = getCard(Game.Pokemon, "en", id)

  private suspend fun CatalogApi.getExpansions() = getExpansions(Game.Pokemon, "en")

  private suspend fun assertCounts(credits: Int, name: String? = null, call: suspend () -> Unit) {
    val before = ledger.spent
    call()
    assertThat(ledger.spent - before, name).isEqualTo(credits)
    assertThat(ledger.reserved, name).isEqualTo(0)
  }

  private fun noAnswer(): Result<ScrydexResponse<*>> =
    Result.failure(ScrydexException.NoAnswer("SocketTimeoutException"))

  /** The page that [request] ends with, with one expansion of that number. */
  private fun expansionPage(request: String, totalCount: Int = 201): Result<ScrydexResponse<*>> {
    val page = request.last().digitToInt()
    return answerOf(pageOf(expansion("zz$page"), page = page, totalCount = totalCount))
  }

  private fun cardPage(request: String): Result<ScrydexResponse<*>> {
    val (expansion, page) = request.split(' ').takeLast(2)
    return answerOf(pageOf(card("$expansion-$page"), page = page.toInt(), totalCount = 101))
  }
}
