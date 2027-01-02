package app.deckbox.network.direct

import androidx.paging.PagingDataEvent
import androidx.paging.PagingDataPresenter
import app.deckbox.backend.contract.search.CardQuery
import app.deckbox.backend.contract.search.TextMatch
import app.deckbox.common.test.db.testCatalog
import app.deckbox.common.test.time.FakeFatherTime
import app.deckbox.core.cards.Card
import app.deckbox.core.cards.CardKey
import app.deckbox.core.cards.ExpansionKey
import app.deckbox.core.catalog.CatalogMode
import app.deckbox.core.games.Game
import app.deckbox.core.pricing.PriceRefresh
import app.deckbox.core.time.nowInstant
import app.deckbox.db.catalog.CatalogDao
import app.deckbox.expansions.catalog.StoreCatalogExpansionRepository
import app.deckbox.features.cards.api.catalog.CardListing
import app.deckbox.features.cards.impl.catalog.StoreCatalogCardRepository
import assertk.assertThat
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isNotNull
import assertk.assertions.isTrue
import kotlin.test.Test
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.datetime.LocalDateTime

/**
 * In direct mode, what is stored is never fetched again unless the user asks, however old it is. Design 0005, section
 * 4. Here with everything that the app would have between a screen and Scrydex: the repositories, the catalog database,
 * the direct client, and the stored count.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class StoredDataCostsNothingTest {

  private val scrydex = FakeScrydexApi().apply { answer = ::answer }
  private val settings = SavedSettings()
  private val time = FakeFatherTime(LocalDateTime(2026, 12, 1, 12, 0))

  private val expansion = ExpansionKey.of(Game.Pokemon, "en", "zz1")
  private val ofExpansion = CardListing.OfExpansion(expansion)
  private val search = CardListing.Search(Game.Pokemon, "en", CardQuery(TextMatch("moth", TextMatch.Mode.Contains)))

  /** One that is in no list, so that opening it is what stores it. */
  private val single = CardKey.of(Game.Pokemon, "en", "zz2-1")
  private val listed = List(CARDS) { CardKey.of(Game.Pokemon, "en", "zz1-${it + 1}") }

  @Test
  fun staleStoredDataIsOpenedForFreeAndRefreshedForWhatItSays() = testCatalog { dao ->
    val first = App(this, dao)
    first.openEverything()
    assertThat(first.usage.observe().value.spentToday).isEqualTo(
      CreditCosts.expansionList(EXPANSIONS) + 2 * CreditCosts.expansionCards(CARDS) + CreditCosts.CARD,
    )

    // Another day, and nothing is left in memory
    time.now = LocalDateTime(2027, 12, 1, 12, 0)
    scrydex.sent.clear()
    val app = App(this, dao)
    app.openEverything()
    assertThat(app.isEverythingStale()).isTrue()
    assertThat(scrydex.sent).isEmpty()
    assertThat(app.usage.observe().value.spentToday).isEqualTo(0)

    app.assertCosts(CreditCosts.expansionList(EXPANSIONS), "expansion list") {
      app.expansions.refreshExpansions(Game.Pokemon, "en").getOrThrow()
    }
    app.assertCosts(CreditCosts.CARD, "one card") {
      app.cards.refresh(listOf(single), withPrices = true).getOrThrow()
    }
    for (listing in listOf(ofExpansion, search)) {
      val pages = checkNotNull(open(app.cards.observeListing(listing))).storedPages
      app.assertCosts(CreditCosts.searchPages(pages), "$listing") {
        present(app, listing).refresh()
        runCurrent()
      }
    }

    // With the lists came prices. They are old again on the next day
    time.now = LocalDateTime(2027, 12, 3, 12, 0)
    advanceTimeBy(1.minutes)
    runCurrent()
    assertThat(app.usage.observe().value.spentToday).isEqualTo(0)
    scrydex.sent.clear()
    val offered = open(app.cards.observePriceRefresh(listed))
    assertThat(offered).isEqualTo(PriceRefresh.OnRequest(credits = CreditCosts.cardBatches(CARDS)))
    assertThat(scrydex.sent).isEmpty()
    app.assertCosts(CreditCosts.cardBatches(CARDS), "prices of cards") {
      app.cards.refreshPrices(listed).getOrThrow()
    }
    app.assertCosts(CreditCosts.expansionCards(CARDS), "prices of an expansion") {
      app.cards.refreshExpansionPrices(expansion).getOrThrow()
    }

    // All that was refreshed is opened for free too
    scrydex.sent.clear()
    app.openEverything()
    assertThat(scrydex.sent).isEmpty()
  }

  /** A run of the app over [dao]. */
  private inner class App(val scope: TestScope, dao: CatalogDao) {
    val usage = StoredDirectModeUsage(settings, settings::flush, time, scope.backgroundScope)
    private val api = scope.directCatalogApi(scrydex, usage.ledger, fatherTime = time)
    val cards = StoreCatalogCardRepository(api, dao, CatalogMode.Direct, time, scope.backgroundScope)
    val expansions = StoreCatalogExpansionRepository(api, dao, CatalogMode.Direct, time, scope.backgroundScope)

    /** As the screens do, and every page of a list. */
    suspend fun openEverything() {
      assertThat(scope.open(expansions.observeExpansions(Game.Pokemon, "en"))?.value?.size).isEqualTo(3)
      assertThat(scope.open(expansions.observeExpansion(expansion))).isNotNull()
      for (listing in listOf(ofExpansion, search)) {
        val list = scope.present(this, listing)
        list.scrollToEnd()
        assertThat(list.snapshot().items.size, "$listing").isEqualTo(CARDS)
      }
      assertThat(scope.open(cards.observeCard(single))?.hasAllPrices).isEqualTo(true)
      // One that came with a list
      assertThat(scope.open(cards.observeCard(listed.first()))?.hasAllPrices).isEqualTo(true)
      assertThat(scope.open(cards.observeCards(listed))?.size).isEqualTo(CARDS)
    }

    suspend fun isEverythingStale(): Boolean {
      val now = time.nowInstant()
      val card = scope.open(cards.observeCard(single))
      return listOf(
        scope.open(expansions.observeExpansions(Game.Pokemon, "en"))?.freshness,
        scope.open(expansions.observeExpansion(expansion))?.freshness,
        scope.open(cards.observeListing(ofExpansion))?.freshness,
        scope.open(cards.observeListing(search))?.freshness,
        card?.details,
        card?.prices,
      ).all { it?.isStale(now) == true }
    }

    suspend fun assertCosts(credits: Int, name: String, action: suspend () -> Unit) {
      scrydex.sent.clear()
      val before = usage.observe().value.spentToday
      action()
      assertThat(scrydex.sent.size, "requests for $name").isEqualTo(credits)
      assertThat(usage.observe().value.spentToday - before, "credits for $name").isEqualTo(credits)
    }
  }

  /** The last value of [flow] once nothing more happens. It stays open, so that a request behind it would be made. */
  private fun <T> TestScope.open(flow: Flow<T>): T? {
    var last: T? = null
    backgroundScope.launch { flow.collect { last = it } }
    runCurrent()
    return last
  }

  private fun TestScope.present(app: App, listing: CardListing): TestList {
    val list = TestList(this)
    backgroundScope.launch { app.cards.pageCards(listing).collectLatest { list.collectFrom(it) } }
    runCurrent()
    return list
  }

  private class TestList(private val scope: TestScope) :
    PagingDataPresenter<Card>(mainContext = StandardTestDispatcher(scope.testScheduler)) {

    override suspend fun presentPagingDataEvent(event: PagingDataEvent<Card>) = Unit

    fun scrollToEnd() {
      get(size - 1)
      scope.runCurrent()
    }
  }

  /** 201 expansions, of which each page has one, and 101 cards in the expansion and in the search. */
  private fun answer(request: String) = when {
    request.startsWith("expansions") -> {
      val page = request.substringAfterLast(' ').toInt()
      answerOf(pageOf(expansion("zz$page"), page = page, totalCount = EXPANSIONS), at = time.nowInstant())
    }
    request.startsWith("card ") -> answerOf(card(request.removePrefix("card ")), at = time.nowInstant())
    request.startsWith("cards of") || request.startsWith("search") -> {
      val page = request.substringAfterLast(' ').toInt()
      val numbers = (1..CARDS).chunked(CreditCosts.CARDS_PER_PAGE)[page - 1]
      val cards = numbers.map { card("zz1-$it") }.toTypedArray()
      answerOf(pageOf(*cards, page = page, totalCount = CARDS), at = time.nowInstant())
    }
    else -> {
      val cards = request.removePrefix("cards ").split(", ").map { card(it) }.toTypedArray()
      answerOf(pageOf(*cards), at = time.nowInstant())
    }
  }

  private companion object {
    const val EXPANSIONS = 201
    const val CARDS = 101
  }
}
