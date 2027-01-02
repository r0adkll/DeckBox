package app.deckbox.features.cards.impl.catalog

import androidx.paging.CombinedLoadStates
import androidx.paging.LoadState
import androidx.paging.PagingDataEvent
import androidx.paging.PagingDataPresenter
import app.deckbox.backend.contract.search.CardQuery
import app.deckbox.backend.contract.search.Clause
import app.deckbox.backend.contract.search.Sort
import app.deckbox.backend.contract.search.TextMatch
import app.deckbox.common.test.catalog.FakeCatalogConnection
import app.deckbox.common.test.db.testCatalog
import app.deckbox.common.test.time.FakeFatherTime
import app.deckbox.core.cards.Card
import app.deckbox.core.cards.ExpansionKey
import app.deckbox.core.catalog.CatalogAccess
import app.deckbox.core.catalog.CatalogMode
import app.deckbox.core.catalog.askedByUser
import app.deckbox.core.games.Game
import app.deckbox.core.time.nowInstant
import app.deckbox.db.catalog.CatalogDao
import app.deckbox.db.catalog.ResultRequest
import app.deckbox.db.catalog.Result_pages
import app.deckbox.db.mapping.saveResultPage
import app.deckbox.db.mapping.toCatalogCards
import app.deckbox.features.cards.api.catalog.CardListing
import app.deckbox.features.cards.api.catalog.CatalogCardRepository
import app.deckbox.network.catalog.GatedCatalogApi
import app.deckbox.network.test.FakeCatalogApi
import app.deckbox.network.test.FakeCatalogApi.Call
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isInstanceOf
import assertk.assertions.isNull
import assertk.assertions.isSameInstanceAs
import assertk.assertions.isTrue
import kotlin.test.Test
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.datetime.LocalDateTime

/** Listings through Paging, the mediator and the real database. */
@OptIn(ExperimentalCoroutinesApi::class)
class CardListingTest {

  private val api = FakeCatalogApi()
  private val time = FakeFatherTime()
  private val now get() = time.nowInstant()
  private val offline = OfflineException()

  private val expansion = CardListing.OfExpansion(ExpansionKey("pokemon:en:base1"))
  private val query = CardQuery(text = TextMatch("char", TextMatch.Mode.Contains))
  private val search = CardListing.Search(Game.Pokemon, "en", query)

  // Loading pages

  @Test
  fun openingAListingFetchesOnePageAndScrollingFetchesTheNext() = listingTest { repository, dao ->
    answerPages()

    val list = present(repository, expansion)
    assertThat(list.numbers()).isEqualTo((1..100).toList())
    assertThat(api.calls).containsExactly(expansionPage(1))

    list.scrollToEnd()
    assertThat(list.numbers()).isEqualTo((1..200).toList())
    list.scrollToEnd()
    list.scrollToEnd()
    assertThat(list.numbers()).isEqualTo((1..250).toList())
    assertThat(api.calls).containsExactly(expansionPage(1), expansionPage(2), expansionPage(3))

    val pages = dao.observeResultPages(expansion.toResultRequest()).first()
    assertThat(pages.map { listOf(it.page, it.count, it.total_count, it.next_page) }).containsExactly(
      listOf(1, 100, 250, 2),
      listOf(2, 100, 250, 3),
      listOf(3, 50, 250, null),
    )
  }

  @Test
  fun aSearchAsksForItsQueryAPageAtATime() = listingTest { repository, _ ->
    answerPages()

    val list = present(repository, search.copy(query = query.copy(page = 7)))
    list.scrollToEnd()

    assertThat(api.calls).containsExactly(
      Call.SearchCards(Game.Pokemon, "en", query.copy(page = 1)),
      Call.SearchCards(Game.Pokemon, "en", query.copy(page = 2)),
    )
  }

  @Test
  fun cardsKeepTheOrderOfTheResponse() = listingTest { repository, _ ->
    api.onSearchCards = {
      val cards = listOf(9, 2, 5).map { number -> card(number) }
      Result.success(page(1, 1..3, total = 3, next = null, at = now).copy(items = cards))
    }

    assertThat(present(repository, search).numbers()).containsExactly(9, 2, 5)
  }

  @Test
  fun aSearchWithNoResultsIsStored() = listingTest { repository, _ ->
    api.onSearchCards = { Result.success(page(1, IntRange.EMPTY, total = 0, next = null, at = now)) }

    assertThat(present(repository, search).numbers()).isEmpty()
    assertThat(present(repository, search).numbers()).isEmpty()

    assertThat(repository.observeListing(search).first()?.totalCount).isEqualTo(0)
    assertThat(api.calls.size).isEqualTo(1)
  }

  // Freshness

  @Test
  fun aFreshListingMakesNoCall() = listingTest { repository, _ ->
    answerPages()
    present(repository, expansion)
    present(repository, search)
    api.calls.clear()

    time.pass(24.hours - 1.milliseconds)
    assertThat(present(repository, search).numbers().size).isEqualTo(100)
    time.pass(6.days)
    assertThat(present(repository, expansion).numbers().size).isEqualTo(100)

    assertThat(api.calls).isEmpty()
  }

  @Test
  fun backendModeFetchesAStaleListingAgainFromItsFirstPage() = listingTest(CatalogMode.Backend) { repository, dao ->
    val windows = mapOf(search to 24.hours, expansion to 7.days)
    windows.forEach { (listing, window) ->
      answerPages()
      present(repository, listing).scrollToEnd()
      api.calls.clear()
      time.pass(window)
      answerPages(first = 1001)

      assertThat(present(repository, listing).numbers()).isEqualTo((1001..1100).toList())

      assertThat(api.calls.size).isEqualTo(1)
      val stored = dao.observeResultPages(listing.toResultRequest()).first()
      assertThat(stored.map { it.page to it.fetched_at }).containsExactly(1 to now)
    }
  }

  @Test
  fun directModeFetchesAStaleListingAgainOnlyWhenAsked() = listingTest(CatalogMode.Direct) { repository, _ ->
    listOf(search, expansion).forEach { listing ->
      answerPages()
      present(repository, listing)
      api.calls.clear()
      time.pass(365.days)
      answerPages(first = 1001)

      val list = present(repository, listing)
      assertThat(list.numbers()).isEqualTo((1..100).toList())
      assertThat(repository.observeListing(listing).first()?.freshness?.isStale(now)).isEqualTo(true)
      assertThat(api.calls).isEmpty()

      list.refresh()
      runCurrent()
      assertThat(list.numbers()).isEqualTo((1001..1100).toList())
      assertThat(repository.observeListing(listing).first()?.freshness?.isStale(now)).isEqualTo(false)
      assertThat(api.calls.size).isEqualTo(1)
    }
  }

  @Test
  fun directModeFetchesAPageOfAStaleListingThatWasNeverStored() = listingTest(CatalogMode.Direct) { repository, _ ->
    answerPages()
    present(repository, expansion)
    api.calls.clear()
    time.pass(365.days)

    val list = present(repository, expansion)
    list.scrollToEnd()

    assertThat(list.numbers()).isEqualTo((1..200).toList())
    assertThat(api.calls).containsExactly(expansionPage(2))
  }

  @Test
  fun whatIsStoredOfAListingIsObserved() = listingTest { repository, _ ->
    answerPages()
    assertThat(repository.observeListing(expansion).first()).isNull()

    val fetched = now
    val list = present(repository, expansion)
    time.pass(1.hours)
    list.scrollToEnd()

    val stored = repository.observeListing(expansion).first()
    assertThat(stored?.totalCount).isEqualTo(250)
    assertThat(stored?.freshness?.fetchedAt, "of the oldest page").isEqualTo(fetched)
  }

  @Test
  fun aListingWithOlderPricesKeepsTheRefreshedOnes() = listingTest { repository, dao ->
    dao.saveCards(listOf(card(1, market = 1.0, pricedAt = now - 3.days)).toCatalogCards(now))
    api.answerBatches(time, market = 9.0)
    assertThat(repository.refreshPrices(listOf(key(1))).isSuccess).isTrue()
    val refreshed = now
    time.pass(1.hours)
    api.onGetExpansionCards = { Result.success(page(1, 1..2, total = 2, next = null, at = now - 3.days)) }

    assertThat(present(repository, expansion).numbers()).containsExactly(1, 2)

    val stored = repository.observeCards(listOf(key(1), key(2))).first()
    assertThat(stored.map { it.market }).containsExactly(9.0, 1.0)
    assertThat(stored.map { it.prices?.fetchedAt }).containsExactly(refreshed, now - 3.days)
  }

  // Failures

  @Test
  fun aFailedFetchLeavesTheStoredPagesAndIsReported() = listingTest(CatalogMode.Backend) { repository, dao ->
    answerPages()
    present(repository, expansion).scrollToEnd()
    val request = expansion.toResultRequest()
    val before = dao.observeResultPages(request).first() to dao.observeResultCards(request).first()
    time.pass(8.days)
    api.onGetExpansionCards = { Result.failure(offline) }

    val list = present(repository, expansion)

    assertThat(list.numbers().take(100)).isEqualTo((1..100).toList())
    assertThat(list.states().refresh).isInstanceOf<LoadState.Error>().transform { it.error }.isSameInstanceAs(offline)
    assertThat(dao.observeResultPages(request).first() to dao.observeResultCards(request).first()).isEqualTo(before)
  }

  @Test
  fun aFailureWithNothingStoredIsReportedAndCanBeRetried() = listingTest { repository, _ ->
    api.onGetExpansionCards = { Result.failure(offline) }
    val list = present(repository, expansion)
    assertThat(list.numbers()).isEmpty()
    assertThat(list.states().refresh).isInstanceOf<LoadState.Error>().transform { it.error }.isSameInstanceAs(offline)

    answerPages()
    list.retry()
    runCurrent()

    assertThat(list.numbers()).isEqualTo((1..100).toList())
  }

  @Test
  fun whileTheCatalogCannotBeAskedStoredCardsStayAndNothingIsRequested() = listingTest { repository, dao ->
    answerPages()
    present(repository, expansion)
    time.pass(8.days)
    api.calls.clear()
    val connection = FakeCatalogConnection()
    val gated = StoreCatalogCardRepository(
      GatedCatalogApi(api, connection),
      dao,
      CatalogMode.Backend,
      time,
      backgroundScope,
    )

    for (access in CatalogAccess.entries - CatalogAccess.Allowed) {
      connection.access = access
      val stored = present(gated, expansion)
      stored.scrollToEnd()
      assertThat(stored.numbers()).isEqualTo((1..100).toList())
      // The refresh of old cards fails first in backend mode, and then no next page is asked for
      assertThat(listOf(stored.states().refresh, stored.states().append).any { it is LoadState.Error }).isTrue()

      val other = present(gated, search)
      assertThat(other.numbers()).isEmpty()
      assertThat(other.states().refresh).isInstanceOf<LoadState.Error>()

      assertThat(gated.fetchNextPage(expansion, after = key(100)).isFailure).isTrue()
      assertThat(gated.refresh(listOf(key(4)), withPrices = true).isFailure).isTrue()
    }
    assertThat(api.calls).isEmpty()

    // A failure is not remembered
    connection.access = CatalogAccess.Allowed
    assertThat(present(gated, search).numbers().size).isEqualTo(100)
  }

  @Test
  fun aFailedNextPageKeepsTheListAndCanBeRetried() = listingTest { repository, _ ->
    answerPages()
    val list = present(repository, expansion)
    api.onGetExpansionCards = { Result.failure(offline) }
    list.scrollToEnd()
    assertThat(list.numbers()).isEqualTo((1..100).toList())
    assertThat(list.states().append).isInstanceOf<LoadState.Error>().transform { it.error }.isSameInstanceAs(offline)

    answerPages()
    list.retry()
    runCurrent()

    assertThat(list.numbers()).isEqualTo((1..200).toList())
  }

  @Test
  fun aDatabaseThatCannotBeReadIsReportedAndMakesNoCall() = listingTest { _, dao ->
    answerPages()
    var isBroken = true
    val broken = object : CatalogDao by dao {
      override fun observeResultPages(request: ResultRequest) =
        if (isBroken) flow<List<Result_pages>> { throw offline } else dao.observeResultPages(request)

      override suspend fun resultPage(request: ResultRequest, page: Int) =
        if (isBroken) throw offline else dao.resultPage(request, page)
    }

    val list = present(StoreCatalogCardRepository(api, broken, CatalogMode.Direct, time, backgroundScope), expansion)

    assertThat(list.states().refresh).isInstanceOf<LoadState.Error>().transform { it.error }.isSameInstanceAs(offline)
    assertThat(api.calls).isEmpty()

    isBroken = false
    list.retry()
    runCurrent()
    assertThat(list.numbers()).isEqualTo((1..100).toList())
  }

  // A refresh that the user pays for

  @Test
  fun inDirectModeARefreshReplacesEveryStoredPage() = listingTest(CatalogMode.Direct) { repository, dao ->
    for (listing in listOf(search, expansion)) {
      answerPages()
      val list = present(repository, listing)
      list.scrollToEnd()
      time.pass(365.days)
      api.calls.clear()
      answerPages(first = 1001)

      // What the button says
      assertThat(repository.observeListing(listing).first()?.storedPages).isEqualTo(2)
      list.refresh()
      runCurrent()
      assertThat(api.calls.size).isEqualTo(2)
      assertThat(repository.observeListing(listing).first()?.freshness?.fetchedAt).isEqualTo(now)

      // Scrolling through what was stored before costs nothing more
      assertThat(repository.listedNumbers(listing)).isEqualTo((1001..1200).toList())
      present(repository, listing)
      assertThat(api.calls.size).isEqualTo(2)
      assertThat(dao.observeResultPages(listing.toResultRequest()).first().map { it.page }).containsExactly(1, 2)
    }
  }

  @Test
  fun inDirectModeARefreshThatFailsMidwayLosesNothing() = listingTest(CatalogMode.Direct) { repository, _ ->
    for (listing in listOf(search, expansion)) {
      answerPages()
      val list = present(repository, listing)
      repeat(2) { list.scrollToEnd() }
      time.pass(365.days)
      answerPages(first = 1001)
      failPage(2)

      list.refresh()
      runCurrent()

      assertThat(repository.listedNumbers(listing)).isEqualTo((1001..1100) + (101..250))
      assertThat(list.states().refresh).isInstanceOf<LoadState.Error>()
      assertThat(repository.observeListing(listing).first()?.freshness?.isStale(now)).isEqualTo(true)

      // The page that was replaced is not paid for again
      answerPages(first = 1001)
      api.calls.clear()
      list.refresh()
      runCurrent()
      assertThat(api.calls.size).isEqualTo(2)
      assertThat(repository.listedNumbers(listing)).isEqualTo((1001..1250).toList())
    }
  }

  @Test
  fun inDirectModeARefreshFollowsAListingThatGotShorter() = listingTest(CatalogMode.Direct) { repository, _ ->
    answerPages()
    val list = present(repository, search)
    repeat(2) { list.scrollToEnd() }
    time.pass(365.days)
    api.calls.clear()
    api.onSearchCards = { Result.success(page(1, 1001..1050, total = 50, next = null, at = now)) }

    list.refresh()
    runCurrent()

    assertThat(list.numbers()).isEqualTo((1001..1050).toList())
    assertThat(api.calls.size).isEqualTo(1)
  }

  // Gaps in the stored pages

  @Test
  fun aPageThatLandsAfterAnotherListWasRefreshedLeavesNoGap() = listingTest(CatalogMode.Backend) { repository, dao ->
    answerPages()
    val late = present(repository, expansion)
    late.scrollToEnd()
    val answer = api.onGetExpansionCards
    val gate = CompletableDeferred<Unit>()
    api.onGetExpansionCards = { call -> answer(call).also { if (call.page == 3) gate.await() } }
    late.scrollToEnd()
    present(repository, expansion).refresh()
    runCurrent()
    gate.complete(Unit)
    runCurrent()
    assertThat(dao.observeResultPages(expansion.toResultRequest()).first().map { it.page }).containsExactly(1, 3)

    val reopened = present(repository, expansion)
    repeat(3) { reopened.scrollToEnd() }

    assertThat(reopened.numbers()).isEqualTo((1..250).toList())
  }

  @Test
  fun aListingWithoutItsFirstPageIsFetchedAgain() = listingTest { repository, dao ->
    answerPages()
    // As when the stored pages are removed while the second is on its way
    dao.saveResultPage(expansion.toResultRequest(), page(2, 101..200, total = 250, next = 3, at = now), now)

    val list = present(repository, expansion)

    assertThat(list.numbers()).isEqualTo((1..100).toList())
    assertThat(api.calls).containsExactly(expansionPage(1))
  }

  @Test
  fun aListingWithoutItsFirstPageCountsAsNotStored() = listingTest { repository, dao ->
    dao.saveResultPage(expansion.toResultRequest(), page(2, 101..200, total = 250, next = 3, at = now), now)

    assertThat(repository.observeListing(expansion).first()).isNull()
  }

  @Test
  fun aNextPageThatDoesNotAdvanceIsNotFollowedForever() = listingTest { repository, _ ->
    api.onGetExpansionCards = { Result.success(page(1, 1..100, total = 250, next = 1, at = now)) }

    val list = present(repository, expansion)

    assertThat(list.numbers()).isEqualTo((1..100).toList())
    assertThat(repository.observeListing(expansion).first()?.totalCount).isEqualTo(250)
  }

  // Stored cards without Paging

  @Test
  fun theStoredCardsOfAListingAreObservedWithoutACall() = listingTest { repository, _ ->
    answerPages()
    assertThat(repository.observeListedCards(expansion).first()).isNull()
    assertThat(repository.observeListedCards(search).first()).isNull()
    assertThat(api.calls).isEmpty()

    present(repository, expansion).scrollToEnd()
    api.calls.clear()
    // A stale list is no reason to fetch either, in any mode
    time.pass(365.days)

    assertThat(repository.listedNumbers(expansion)).isEqualTo((1..200).toList())
    assertThat(api.calls).isEmpty()
  }

  @Test
  fun aStoredSearchWithoutResultsIsNotTakenForOneThatWasNotMade() = listingTest { repository, _ ->
    api.onSearchCards = { Result.success(page(1, IntRange.EMPTY, total = 0, next = null, at = now)) }
    present(repository, search)

    assertThat(repository.observeListedCards(search).first()).isEqualTo(emptyList())
  }

  @Test
  fun storedCardsBehindAGapAreLeftOut() = listingTest { repository, dao ->
    answerPages()
    present(repository, expansion)
    dao.saveResultPage(expansion.toResultRequest(), page(3, 201..250, total = 250, next = null, at = now), now)

    assertThat(repository.listedNumbers(expansion)).isEqualTo((1..100).toList())
  }

  @Test
  fun theNextPageIsFetchedUntilThereIsNoMore() = listingTest { repository, _ ->
    answerPages()

    assertThat(repository.fetchNextPage(expansion, after = null).isSuccess).isEqualTo(true)
    assertThat(repository.listedNumbers(expansion)).isEqualTo((1..100).toList())
    repository.fetchNextPage(expansion, after = key(100))
    repository.fetchNextPage(expansion, after = key(200))
    assertThat(repository.listedNumbers(expansion)).isEqualTo((1..250).toList())

    assertThat(repository.fetchNextPage(expansion, after = key(250)).isSuccess).isEqualTo(true)
    assertThat(api.calls).containsExactly(expansionPage(1), expansionPage(2), expansionPage(3))
  }

  @Test
  fun aPageStoredInTheMeantimeIsNotFollowedByAnother() = listingTest { repository, _ ->
    answerPages()
    present(repository, expansion).scrollToEnd()
    api.calls.clear()

    repository.fetchNextPage(expansion, after = null)
    repository.fetchNextPage(expansion, after = key(100))

    assertThat(api.calls).isEmpty()
  }

  @Test
  fun aListAndAPagerThatWantTheSamePageMakeOneCall() = listingTest { repository, _ ->
    answerPages()
    val list = present(repository, expansion)
    val answer = api.onGetExpansionCards
    val gate = CompletableDeferred<Unit>()
    api.onGetExpansionCards = { call -> answer(call).also { gate.await() } }

    list.scrollToEnd()
    val next = launch { repository.fetchNextPage(expansion, after = key(100)) }
    runCurrent()
    gate.complete(Unit)
    next.join()
    runCurrent()

    assertThat(api.calls).containsExactly(expansionPage(1), expansionPage(2))
    assertThat(list.numbers()).isEqualTo((1..200).toList())
  }

  @Test
  fun aNextPageIsStoredEvenIfTheCallerLeaves() = listingTest { repository, _ ->
    answerPages()
    val answer = api.onGetExpansionCards
    val gate = CompletableDeferred<Unit>()
    api.onGetExpansionCards = { call -> answer(call).also { gate.await() } }

    val caller = launch { repository.fetchNextPage(expansion, after = null) }
    runCurrent()
    caller.cancel()
    gate.complete(Unit)
    runCurrent()
    repository.fetchNextPage(expansion, after = null)

    assertThat(repository.listedNumbers(expansion)).isEqualTo((1..100).toList())
    assertThat(api.calls).containsExactly(expansionPage(1))
  }

  @Test
  fun aFailedNextPageIsReportedAndKeepsTheStoredCards() = listingTest { repository, _ ->
    answerPages()
    present(repository, expansion)
    api.onGetExpansionCards = { Result.failure(offline) }

    assertThat(repository.fetchNextPage(expansion, after = key(100)).exceptionOrNull()).isEqualTo(offline)
    assertThat(repository.listedNumbers(expansion)).isEqualTo((1..100).toList())
  }

  // Changes while a list is open

  @Test
  fun aListThatWasReadToItsEndCanBeRefreshedAndReadAgain() = listingTest(CatalogMode.Backend) { repository, _ ->
    answerPages()
    val list = present(repository, expansion)
    repeat(3) { list.scrollToEnd() }
    api.calls.clear()
    answerPages(first = 1001)

    list.refresh()
    runCurrent()
    assertThat(list.numbers()).isEqualTo((1001..1100).toList())
    assertThat(api.calls).containsExactly(expansionPage(1))

    repeat(3) { list.scrollToEnd() }
    assertThat(list.numbers()).isEqualTo((1001..1250).toList())
    assertThat(api.calls.size).isEqualTo(3)
  }

  @Test
  fun newPricesReachAnOpenList() = listingTest { repository, _ ->
    answerPages()
    val list = present(repository, expansion)
    api.answerBatches(time, market = 42.0)

    repository.refresh(listOf(key(3)), withPrices = true)
    runCurrent()

    assertThat(list.snapshot().items[2].variants.single().rawPrices?.single()?.market).isEqualTo(42.0)
    assertThat(list.numbers()).isEqualTo((1..100).toList())
  }

  // The canonical form

  @Test
  fun searchesThatMeanTheSameHaveOneForm() {
    val fire = Clause.AnyOf("types", listOf("Fire", "Water"))
    val rare = Clause.Not(Clause.AnyOf("rarity", listOf("Rare", "Common")))
    val request = search.copy(query = query.copy(clauses = listOf(fire, rare))).toResultRequest()

    val same = listOf(
      query.copy(clauses = listOf(rare, fire)),
      query.copy(clauses = listOf(fire, rare, fire)),
      query.copy(clauses = listOf(fire.copy(values = listOf("Water", "Fire", "Water")), rare)),
      query.copy(clauses = listOf(fire, Clause.Not(Clause.AnyOf("rarity", listOf("Common", "Rare"))))),
      query.copy(clauses = listOf(fire, rare), descending = true),
      query.copy(clauses = listOf(fire, rare), page = 4),
    )
    same.forEach { assertThat(search.copy(query = it).toResultRequest(), "$it").isEqualTo(request) }
  }

  @Test
  fun searchesThatDifferDoNotShareAForm() {
    val requests = listOf(
      search,
      search.copy(language = "ja"),
      search.copy(game = Game.Lorcana),
      search.copy(query = query.copy(descending = false)),
      search.copy(query = query.copy(sort = Sort.Name)),
      search.copy(query = query.copy(sort = Sort.Name, descending = true)),
      search.copy(query = query.copy(text = TextMatch("char", TextMatch.Mode.Prefix))),
      search.copy(query = query.copy(clauses = listOf(Clause.Equals("types", "Fire")))),
      search.copy(query = query.copy(clauses = listOf(Clause.Contains("types", "Fire")))),
      expansion,
      CardListing.OfExpansion(ExpansionKey("pokemon:en:base2")),
      CardListing.OfExpansion(ExpansionKey("pokemon:ja:base1")),
    ).map { it.toResultRequest() }

    assertThat(requests.distinct().size).isEqualTo(requests.size)
  }

  private suspend fun CatalogCardRepository.listedNumbers(listing: CardListing): List<Int>? =
    observeListedCards(listing).first()?.map { it.number.toInt() }

  // Failures that were paid for, and that the API gives again

  @Test
  fun aFirstPageThatFailedIsSentAgainOnceItIsForgotten() = listingTest(CatalogMode.Direct) { repository, _ ->
    api.remembersFailures = true
    for (listing in listOf(search, expansion)) {
      failPage(1)
      present(repository, listing)
      answerPages()
      api.calls.clear()

      // Opened again. Nor does trying again help by itself: nothing says that the user did
      val list = present(repository, listing)
      list.retry()
      runCurrent()
      assertThat(api.calls).isEmpty()

      api.forget(list.states().refresh.failure)
      list.retry()
      runCurrent()
      assertThat(api.calls.size).isEqualTo(1)
      assertThat(list.numbers()).isEqualTo((1..100).toList())
    }
  }

  @Test
  fun aLaterPageThatFailedIsSentAgainOnceItIsForgotten() = listingTest(CatalogMode.Direct) { repository, _ ->
    api.remembersFailures = true
    for (listing in listOf(search, expansion)) {
      answerPages()
      failPage(2)
      present(repository, listing).scrollToEnd()
      answerPages()
      api.calls.clear()

      val list = present(repository, listing)
      list.scrollToEnd()
      assertThat(repository.fetchNextPage(listing, after = key(100)).isFailure).isTrue()
      assertThat(api.calls).isEmpty()

      api.forget(list.states().append.failure)
      list.retry()
      runCurrent()
      assertThat(api.calls.size).isEqualTo(1)
      assertThat(list.numbers()).isEqualTo((1..200).toList())
    }
  }

  /** After the screen is opened again it shows the offer without the failure. */
  @Test
  fun aRefreshOfStoredPagesIsAlwaysSent() = listingTest(CatalogMode.Direct) { repository, _ ->
    api.remembersFailures = true
    for (listing in listOf(search, expansion)) {
      answerPages()
      present(repository, listing)
      time.pass(365.days)
      failPage(1)
      present(repository, listing).refresh()
      runCurrent()
      answerPages(first = 1001)
      api.calls.clear()

      val list = present(repository, listing)
      assertThat(api.calls).isEmpty()
      list.refresh()
      runCurrent()

      assertThat(api.calls.size).isEqualTo(1)
      assertThat(list.numbers()).isEqualTo((1001..1100).toList())
    }
  }

  @Test
  fun aNextPageThatTheUserAsksForIsAlwaysSent() = listingTest(CatalogMode.Direct) { repository, _ ->
    api.remembersFailures = true
    failPage(1)
    repository.fetchNextPage(search, after = null)
    repository.fetchNextPage(search, after = null)
    assertThat(api.calls.size).isEqualTo(1)

    answerPages()
    assertThat(askedByUser { repository.fetchNextPage(search, after = null) }.isSuccess).isTrue()
    assertThat(api.calls.size).isEqualTo(2)
  }

  private val LoadState.failure: Throwable get() = (this as LoadState.Error).error

  private fun expansionPage(page: Int) = Call.GetExpansionCards(Game.Pokemon, "en", "base1", page)

  /** Answers with 250 cards in three pages, numbered from [first]. */
  private fun answerPages(first: Int = 1) {
    fun answer(page: Int) = Result.success(
      when (page) {
        1 -> page(1, first..first + 99, total = 250, next = 2, at = now)
        2 -> page(2, first + 100..first + 199, total = 250, next = 3, at = now)
        else -> page(3, first + 200..first + 249, total = 250, next = null, at = now)
      },
    )
    api.onGetExpansionCards = { answer(it.page) }
    api.onSearchCards = { answer(it.query.page) }
  }

  /** Makes [page] fail, and leaves the other pages as they are. */
  private fun failPage(page: Int) {
    val onCards = api.onGetExpansionCards
    val onSearch = api.onSearchCards
    api.onGetExpansionCards = { if (it.page == page) Result.failure(offline) else onCards(it) }
    api.onSearchCards = { if (it.query.page == page) Result.failure(offline) else onSearch(it) }
  }

  /** Opens [listing] as a screen would, and waits until it has settled. */
  private fun TestScope.present(repository: CatalogCardRepository, listing: CardListing): TestList {
    val list = TestList(this)
    backgroundScope.launch { repository.pageCards(listing).collectLatest { list.collectFrom(it) } }
    runCurrent()
    return list
  }

  private class TestList(private val scope: TestScope) :
    PagingDataPresenter<Card>(mainContext = StandardTestDispatcher(scope.testScheduler)) {

    override suspend fun presentPagingDataEvent(event: PagingDataEvent<Card>) = Unit

    fun numbers(): List<Int> = snapshot().items.map { it.number.toInt() }

    fun states(): CombinedLoadStates = checkNotNull(loadStateFlow.value)

    fun scrollToEnd() {
      get(size - 1)
      scope.runCurrent()
    }
  }

  /** Runs [block] once for each of [modes], with a new database. */
  private fun listingTest(
    vararg modes: CatalogMode = CatalogMode.entries.toTypedArray(),
    block: suspend TestScope.(CatalogCardRepository, CatalogDao) -> Unit,
  ) = modes.forEach { mode ->
    api.calls.clear()
    time.now = LocalDateTime(2026, 12, 1, 0, 0)
    testCatalog { dao -> block(StoreCatalogCardRepository(api, dao, mode, time, backgroundScope), dao) }
  }
}
