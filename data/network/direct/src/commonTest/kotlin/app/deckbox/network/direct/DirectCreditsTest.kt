package app.deckbox.network.direct

import app.deckbox.backend.contract.search.CardQuery
import app.deckbox.backend.contract.search.TextMatch
import app.deckbox.backend.scrydex.ScrydexCredits
import app.deckbox.backend.scrydex.ScrydexException
import app.deckbox.backend.scrydex.ScrydexResponse
import app.deckbox.core.catalog.askedByUser
import app.deckbox.core.games.Game
import app.deckbox.network.catalog.CatalogApi
import app.deckbox.network.catalog.ChargedFailureException
import app.deckbox.network.catalog.ChargedFailures
import app.deckbox.network.catalog.NoScrydexKeyException
import app.deckbox.network.catalog.RequestRejectedException
import app.deckbox.network.catalog.UnsupportedSearchException
import assertk.assertThat
import assertk.assertions.contains
import assertk.assertions.containsExactly
import assertk.assertions.doesNotContain
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isInstanceOf
import assertk.assertions.isTrue
import kotlin.test.Test
import kotlin.test.assertFailsWith
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.yield

/** Design 0002, "How credits are counted" and the two rules after it. */
@OptIn(ExperimentalCoroutinesApi::class)
class DirectCreditsTest {

  private val scrydex = FakeScrydexApi()
  private val ledger = FakeCreditLedger()
  private lateinit var failures: ChargedFailures
  private val keySaves = MutableStateFlow(0)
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
    ledger.onReserved = {
      call.cancel()
      yield()
    }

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

    assertThat(api.getExpansions().unwrapped()).failed().isInstanceOf<ScrydexException.Unreadable>()

    assertThat(scrydex.sent.size).isEqualTo(3)
    assertThat(ledger.reserved).isEqualTo(0)

    assertCounts(0) { assertThat(api.getExpansions().unwrapped()).failed().isInstanceOf<ScrydexException.Unreadable>() }
  }

  /** Otherwise a wrong total would be paid for, page after page. */
  @Test
  fun anEmptyPageBeforeTheLastEndsTheCall() = test { api ->
    scrydex.answer = {
      if (it.endsWith("1")) expansionPage(it, totalCount = 901) else answerOf(pageOf<Any>(page = 2, totalCount = 901))
    }

    assertThat(api.getExpansions().unwrapped()).failed().isInstanceOf<ScrydexException.Unreadable>()

    assertThat(scrydex.sent).containsExactly("expansions en 1", "expansions en 2")
    assertThat(ledger.spent).isEqualTo(2)
    assertThat(ledger.reserved).isEqualTo(0)

    assertCounts(0) { assertThat(api.getExpansions().unwrapped()).failed().isInstanceOf<ScrydexException.Unreadable>() }
    assertThat(scrydex.sent.size).isEqualTo(2)
  }

  /** Its total is as wrong as the rest of it, so the pages from before stay. */
  @Test
  fun anEmptyPageThatWasFreeIsAskedForAgain() = test { api ->
    scrydex.answer = {
      if (it.endsWith("1")) {
        expansionPage(it)
      } else {
        answerOf(pageOf<Any>(page = 2, totalCount = 301), cost = 0)
      }
    }

    repeat(2) { assertThat(api.getExpansions().unwrapped()).failed().isInstanceOf<ScrydexException.Unreadable>() }

    assertThat(scrydex.sent).containsExactly("expansions en 1", "expansions en 2", "expansions en 2")
  }

  /** Known, so that a later call reserves all its pages at once also for prices. */
  @Test
  fun theNumberOfPagesOfAnExpansionIsRemembered() = test { api ->
    scrydex.answer = { cardPage(it) }

    repeat(2) { api.getExpansionPrices(Game.Pokemon, "en", "zz1") }

    assertThat(ledger.reservations).containsExactly(1, 1, 2)
  }

  // Nothing is paid for twice

  /** It was paid for, and nobody got it as a list. The one after that is a refresh. */
  @Test
  fun theListThatOneExpansionNeededIsTheNextList() = test { api ->
    scrydex.answer = { expansionPage(it) }
    api.getExpansion(Game.Pokemon, "en", "zz1")

    assertThat(api.getExpansions().getOrThrow().map { it.id }).containsExactly("zz1", "zz2", "zz3")
    assertThat(ledger.spent).isEqualTo(3)

    assertThat(api.getExpansions().isSuccess).isTrue()
    assertThat(ledger.spent).isEqualTo(6)
  }

  @Test
  fun callsForTheSameThingAtTheSameTimePayForItOnce() = test { api ->
    val error = ScrydexException.Rejected(charged, status = 500, code = null)
    val calls = listOf<Triple<String, Int, suspend () -> Result<*>>>(
      Triple("the list", 3) { api.getExpansions() },
      Triple("prices of an expansion", 2) { api.getExpansionPrices(Game.Pokemon, "en", "zz1") },
      Triple("a page", 1) { api.getExpansionCards(Game.Pokemon, "en", "zz2", page = 1) },
      Triple("a card", 1) { api.getCard() },
      Triple("a card that fails", 1) { api.getCard("zz1-500") },
      Triple("cards", 1) { api.getCards(Game.Pokemon, "en", listOf("zz1-1", "zz1-2")) },
      Triple("prices", 1) { api.getPrices(Game.Pokemon, "en", listOf("zz1-1")) },
      Triple("a search", 1) { api.searchCards(Game.Pokemon, "en", CardQuery()) },
    )
    scrydex.answer = {
      delay(1)
      when {
        it == "card zz1-500" -> Result.failure(error)
        it.startsWith("card ") -> answerOf(card("zz1-7"))
        it.startsWith("expansions") -> expansionPage(it)
        it.startsWith("cards of") -> cardPage(it)
        else -> answerOf(pageOf(card("zz1-1")))
      }
    }

    for ((name, credits, call) in calls) {
      assertCounts(credits, name) {
        val results = List(3) { async { call() } }.awaitAll()
        assertThat(results.map { it.isSuccess }.distinct(), name).containsExactly(name != "a card that fails")
      }
    }
  }

  @Test
  fun aListAndOneOfItsExpansionsPayForItOnce() = test { api ->
    scrydex.answer = {
      delay(1)
      expansionPage(it)
    }

    listOf(
      async { api.getExpansion(Game.Pokemon, "en", "zz1").isSuccess },
      async { api.getExpansions().isSuccess },
      async { api.getExpansion(Game.Pokemon, "en", "zz2").isSuccess },
    ).awaitAll()

    assertThat(ledger.spent).isEqualTo(3)
  }

  /** The one that stays must not pay again for what the other had sent. */
  @Test
  fun aCallGoesOnWhileAnyCallerWaits() = test { api ->
    scrydex.answer = {
      delay(10)
      answerOf(card("zz1-7"))
    }
    val first = launch { api.getCard() }
    val second = async { api.getCard() }
    delay(1)

    first.cancelAndJoin()

    assertThat(second.await().isSuccess).isTrue()
    assertThat(ledger.spent).isEqualTo(1)
  }

  /** The pages are complete by then, but the caller did not get them. */
  @Test
  fun pagesThatNobodyReceivedAreKept() = test { api ->
    val calls = listOf<suspend () -> Result<*>>(
      { api.getExpansions() },
      { api.getExpansionPrices(Game.Pokemon, "en", "zz1") },
    )
    for (call in calls) {
      lateinit var caller: Job
      scrydex.answer = {
        if (it.startsWith("expansions")) {
          if (it.endsWith("3")) caller.cancel()
          expansionPage(it)
        } else {
          if (it.endsWith("2")) caller.cancel()
          cardPage(it)
        }
      }
      var isDelivered = false
      caller = launch {
        isDelivered = call().isSuccess
      }
      caller.join()
      assertThat(isDelivered).isFalse()
      scrydex.sent.clear()

      assertThat(call().isSuccess).isTrue()

      assertThat(scrydex.sent).isEmpty()
      assertThat(ledger.reserved).isEqualTo(0)
    }
  }

  /** A request can take a while to end. The page that it still brings is not asked for again. */
  @Test
  fun aCallWaitsForACancelledOneToEnd() = test { api ->
    scrydex.answer = { request ->
      if (request.endsWith("2")) withContext(NonCancellable) { delay(10) }
      expansionPage(request)
    }
    val first = launch { api.getExpansions() }
    delay(1)
    first.cancel()
    runCurrent()

    assertThat(api.getExpansions().isSuccess).isTrue()

    assertThat(scrydex.sent).containsExactly("expansions en 1", "expansions en 2", "expansions en 3")
  }

  // Failures that were paid for

  /** The one that failed is not the first that this call would send. */
  @Test
  fun aCallWithAPageThatFailedSendsNoneOfTheOthers() = test { api ->
    val error = ScrydexException.Rejected(charged, status = 500, code = null)
    scrydex.answer = { Result.failure(error) }
    api.getExpansionCards(Game.Pokemon, "en", "zz1", page = 3)
    scrydex.answer = { cardPage(it, totalCount = 201) }

    assertThat(api.getExpansionPrices(Game.Pokemon, "en", "zz1").unwrapped().exceptionOrNull()).isEqualTo(error)

    assertThat(scrydex.sent).containsExactly("cards of en zz1 3", "cards of en zz1 1")
    assertThat(ledger.reserved).isEqualTo(0)
  }

  // Which ones those are: design 0002, amendment 8 (maintainer decisions of 2027-01-02)

  @Test
  fun anAnswerThatCannotBeReadIsNotAskedForAgain() = test { api ->
    for (cost in listOf(1, null)) {
      val error = ScrydexException.Unreadable(ScrydexCredits(cost = cost, remaining = null))
      scrydex.answer = { Result.failure(error) }
      assertCounts(1, "$cost") {
        repeat(2) { assertThat(api.getCard("zz1-$cost").unwrapped().exceptionOrNull()).isEqualTo(error) }
      }
    }
  }

  /** It can arrive in full the next time, but that is for the user to decide. */
  @Test
  fun anAnswerThatBrokeOffIsAskedForAgainOnlyByATap() = test { api ->
    val error = ScrydexException.Incomplete(charged, "EOFException")
    scrydex.answer = { Result.failure(error) }

    assertCounts(1) { repeat(2) { assertThat(api.getCard().unwrapped().exceptionOrNull()).isEqualTo(error) } }

    failures.forget(api.getCard().exceptionOrNull()!!)
    scrydex.answer = { answerOf(card("zz1-7")) }
    assertCounts(1) { assertThat(api.getCard().isSuccess).isTrue() }
  }

  @Test
  fun onlyAFailureThatSaysItWasFreeIsRepeated() = test { api ->
    for ((cost, requests) in mapOf(0 to 2, 1 to 1, null to 1)) {
      val credits = ScrydexCredits(cost = cost, remaining = null)
      val errors = listOf(
        ScrydexException.Rejected(credits, status = 500, code = null),
        ScrydexException.NotFound(credits),
        ScrydexException.Unreadable(credits),
        ScrydexException.Incomplete(credits, "EOFException"),
      )
      for ((index, error) in errors.withIndex()) {
        scrydex.sent.clear()
        scrydex.answer = { Result.failure(error) }
        repeat(2) { assertThat(api.getCard("zz$index-$cost").unwrapped().exceptionOrNull()).isEqualTo(error) }
        assertThat(scrydex.sent.size, "$error for $cost").isEqualTo(requests)
      }

      scrydex.sent.clear()
      scrydex.answer = { answerOf(card("zp1-7", isOnlineOnly = true), cost = cost) }
      repeat(2) { assertThat(api.getCard("zp1-$cost").isFailure).isTrue() }
      assertThat(scrydex.sent.size, "a card of Pocket for $cost").isEqualTo(requests)
    }
  }

  @Test
  fun aFailureOfTheOldKeyIsNotRememberedForTheNewOne() = test { api ->
    scrydex.answer = {
      // While the request is on its way
      if (scrydex.sent.size == 1) keySaves.value++
      Result.failure(ScrydexException.NotFound(charged))
    }

    repeat(3) { assertThat(api.getCard().isFailure).isTrue() }

    assertThat(scrydex.sent).containsExactly("card zz1-7", "card zz1-7")
  }

  @Test
  fun askingAgainDoesNotForgetAFailure() = test { api ->
    scrydex.answer = { Result.failure(ScrydexException.NotFound(charged)) }

    repeat(3) { assertThat(api.getCard().isFailure).isTrue() }

    assertThat(scrydex.sent).containsExactly("card zz1-7")
  }

  // A tap

  @Test
  fun aRetrySendsTheRequestThatFailedAndNoOther() = test { api ->
    scrydex.answer = { Result.failure(ScrydexException.Rejected(charged, status = 500, code = null)) }
    val shown = api.getCard("zz1-7").exceptionOrNull() as ChargedFailureException
    api.getCard("zz1-8")
    scrydex.sent.clear()

    // Another object for the same request, and wrapped on its way
    val other = ChargedFailureException(shown.request, IllegalStateException())
    failures.forget(IllegalStateException("made up", other))

    repeat(2) { listOf("zz1-7", "zz1-8").forEach { api.getCard(it) } }
    assertThat(scrydex.sent).containsExactly("card zz1-7")
  }

  @Test
  fun aFailureThatIsNotRememberedForgetsNothing() = test { api ->
    val error = ScrydexException.NotFound(charged)
    scrydex.answer = { Result.failure(error) }
    api.getCard()

    for (other in listOf(error, ScrydexException.NoAnswer("made up"), DailyCreditLimitReachedException())) {
      failures.forget(other)
      api.getCard()
    }

    assertThat(scrydex.sent).containsExactly("card zz1-7")
  }

  @Test
  fun aRetryOfAListAsksOnlyForThePagesThatAreMissing() = test { api ->
    scrydex.answer = {
      if (it.endsWith("2")) Result.failure(ScrydexException.NotFound(charged)) else expansionPage(it)
    }
    failures.forget(api.getExpansions().exceptionOrNull()!!)
    scrydex.sent.clear()
    scrydex.answer = { expansionPage(it) }

    assertThat(api.getExpansions().isSuccess).isTrue()

    assertThat(scrydex.sent).containsExactly("expansions en 2", "expansions en 3")
  }

  /** After a screen is opened again it has no failure to forget. */
  @Test
  fun whatTheUserAsksForIsSentAlsoAfterAFailure() = test { api ->
    val calls = listOf<Pair<String, suspend () -> Result<*>>>(
      "the list" to { api.getExpansions() },
      "prices of an expansion" to { api.getExpansionPrices(Game.Pokemon, "en", "zz1") },
      "a page" to { api.getExpansionCards(Game.Pokemon, "en", "zz2", page = 1) },
      "a card" to { api.getCard() },
      "cards" to { api.getCards(Game.Pokemon, "en", listOf("zz1-1", "zz1-2")) },
      "prices" to { api.getPrices(Game.Pokemon, "en", listOf("zz1-1")) },
      "a search" to { api.searchCards(Game.Pokemon, "en", CardQuery()) },
    )
    // Also one that no screen repeats
    for (status in listOf(500, 400)) {
      scrydex.answer = { Result.failure(ScrydexException.Rejected(charged, status, code = null)) }
      for ((name, call) in calls) {
        keySaves.value++
        assertCounts(1, name) { repeat(2) { assertThat(call().isFailure).isTrue() } }
        assertCounts(1, name) { assertThat(askedByUser { call() }.isFailure).isTrue() }
        assertCounts(0, "$name, opened again") { assertThat(call().isFailure).isTrue() }
      }
    }
  }

  @Test
  fun aListIsRefreshedAlsoIfALaterPageHadFailed() = test { api ->
    scrydex.answer = {
      if (it.endsWith("2")) Result.failure(ScrydexException.NotFound(charged)) else expansionPage(it)
    }
    api.getExpansions()
    scrydex.sent.clear()
    scrydex.answer = { expansionPage(it) }

    assertThat(askedByUser { api.getExpansions() }.isSuccess).isTrue()

    assertThat(scrydex.sent).containsExactly("expansions en 2", "expansions en 3")
  }

  /** The user has paid for a new one, and that one is for whoever needs it next. */
  @Test
  fun aRefreshIsNeverTheListThatOneExpansionNeeded() = test { api ->
    scrydex.answer = { expansionPage(it) }
    api.getExpansion(Game.Pokemon, "en", "zz1")
    assertThat(ledger.spent).isEqualTo(3)

    assertCounts(3) { assertThat(askedByUser { api.getExpansions() }.isSuccess).isTrue() }
    assertCounts(3) { assertThat(askedByUser { api.getExpansion(Game.Pokemon, "en", "zz1") }.isSuccess).isTrue() }
  }

  @Test
  fun aRefreshJoinsTheSameCallThatIsRunning() = test { api ->
    scrydex.answer = {
      delay(1)
      expansionPage(it)
    }

    assertCounts(3) {
      listOf(async { api.getExpansions() }, async { askedByUser { api.getExpansions() } }).awaitAll()
    }
  }

  /** What the user typed is in the request. */
  @Test
  fun aFailureDoesNotSayWhatWasSearchedFor() = test { api ->
    scrydex.answer = { Result.failure(ScrydexException.Rejected(charged, status = 500, code = null)) }

    val failure = api.searchCards(Game.Pokemon, "en", CardQuery(text = TextMatch("private", TextMatch.Mode.Contains)))
      .exceptionOrNull()!!

    assertThat(failure.stackTraceToString()).doesNotContain("private")
    assertThat(failure.stackTraceToString()).contains("500")
  }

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
      assertThat(api.getCard("zz1-$index").unwrapped().exceptionOrNull(), "$error").isEqualTo(error)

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

    repeat(2) { assertThat(api.getCard("zp1-7").unwrapped()).failed().isInstanceOf<ScrydexException.NotFound>() }

    assertThat(scrydex.sent).containsExactly("card zp1-7")
  }

  @Test
  fun aPageOfTheListThatFailedIsNotRepeatedByAnotherCall() = test { api ->
    val error = ScrydexException.Rejected(charged, status = 500, code = null)
    scrydex.answer = { if (it.endsWith("2")) Result.failure(error) else expansionPage(it) }
    api.getExpansions()
    scrydex.sent.clear()

    assertThat(api.getExpansions().unwrapped().exceptionOrNull()).isEqualTo(error)
    assertThat(api.getExpansion(Game.Pokemon, "en", "zz1").unwrapped().exceptionOrNull()).isEqualTo(error)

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
    val api = directCatalogApi(scrydex, ledger, keySaves)
    failures = api
    block(api)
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

  private fun cardPage(request: String, totalCount: Int = 101): Result<ScrydexResponse<*>> {
    val (expansion, page) = request.split(' ').takeLast(2)
    return answerOf(pageOf(card("$expansion-$page"), page = page.toInt(), totalCount = totalCount))
  }
}
