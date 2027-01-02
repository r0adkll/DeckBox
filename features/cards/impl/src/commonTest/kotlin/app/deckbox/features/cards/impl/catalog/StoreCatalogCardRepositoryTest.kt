package app.deckbox.features.cards.impl.catalog

import app.cash.turbine.test
import app.deckbox.backend.contract.CardBatchDto
import app.deckbox.common.test.db.createTestDriver
import app.deckbox.common.test.db.testCatalog
import app.deckbox.common.test.time.FakeFatherTime
import app.deckbox.core.cards.ExpansionKey
import app.deckbox.core.catalog.CatalogMode
import app.deckbox.core.catalog.askedByUser
import app.deckbox.core.games.Game
import app.deckbox.core.pricing.PriceRefresh
import app.deckbox.core.time.nowInstant
import app.deckbox.db.catalog.CatalogDao
import app.deckbox.db.mapping.toCard
import app.deckbox.db.mapping.toCatalogCards
import app.deckbox.db.user.UserDatabase
import app.deckbox.db.user.UserDatabaseComponent
import app.deckbox.db.user.UserDatabaseDriver
import app.deckbox.db.user.ensureSnapshot
import app.deckbox.features.cards.api.catalog.CatalogCardRepository
import app.deckbox.network.test.FakeCatalogApi
import app.deckbox.network.test.FakeCatalogApi.Call
import assertk.assertFailure
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isInstanceOf
import assertk.assertions.isNotNull
import assertk.assertions.isNull
import assertk.assertions.isSameInstanceAs
import assertk.assertions.isTrue
import kotlin.test.Test
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.datetime.LocalDateTime

@OptIn(ExperimentalCoroutinesApi::class)
class StoreCatalogCardRepositoryTest {

  private val api = FakeCatalogApi()
  private val time = FakeFatherTime()
  private val now get() = time.nowInstant()
  private val offline = OfflineException()

  // One card

  @Test
  fun aCardThatIsNotStoredIsFetchedInBothModes() = repositoryTest { repository, _ ->
    api.onGetCard = { Result.success(card(4, market = 10.0, pricedAt = now)) }

    val stored = repository.observeCard(key(4)).first()

    assertThat(stored.market).isEqualTo(10.0)
    assertThat(stored.details.fetchedAt).isEqualTo(now)
    assertThat(stored.prices?.fetchedAt).isEqualTo(now)
    assertThat(api.calls).containsExactly(Call.GetCard(Game.Pokemon, "en", "base1-4"))
  }

  @Test
  fun aFreshCardMakesNoCall() = repositoryTest { repository, dao ->
    dao.saveCards(listOf(card(4, market = 10.0, pricedAt = now)).toCatalogCards(now))
    time.pass(23.hours)

    repository.observeCard(key(4)).test {
      assertThat(awaitItem().market).isEqualTo(10.0)
      runCurrent()
      expectNoEvents()
    }

    assertThat(api.calls).isEmpty()
  }

  @Test
  fun aStoredCardWhosePricesWereNeverFetchedIsFetchedInBothModes() = repositoryTest { repository, dao ->
    dao.saveCards(listOf(card(4)).toCatalogCards(now))
    api.onGetCard = { Result.success(card(4, market = 10.0, pricedAt = now)) }

    repository.observeCard(key(4)).test {
      val unpriced = awaitItem()
      assertThat(unpriced.prices).isNull()
      assertThat(unpriced.hasAllPrices).isEqualTo(false)
      assertThat(awaitItem().market).isEqualTo(10.0)
    }

    assertThat(api.calls.size).isEqualTo(1)
  }

  @Test
  fun backendModeFetchesStalePricesBehindTheStoredCard() = repositoryTest(CatalogMode.Backend) { repository, dao ->
    dao.saveCards(listOf(card(4, market = 10.0, pricedAt = now)).toCatalogCards(now))
    time.pass(24.hours)
    api.onGetCard = { Result.success(card(4, market = 12.0, pricedAt = now)) }

    repository.observeCard(key(4)).test {
      assertThat(awaitItem().market).isEqualTo(10.0)
      assertThat(awaitItem().market).isEqualTo(12.0)
    }

    assertThat(api.calls.size).isEqualTo(1)
  }

  @Test
  fun backendModeWaitsForTheNextPriceRefresh() = repositoryTest(CatalogMode.Backend) { repository, dao ->
    val priced = card(4, market = 10.0, pricedAt = now, refreshNotBefore = now + 72.hours)
    dao.saveCards(listOf(priced).toCatalogCards(now))
    api.onGetCard = { Result.success(card(4, market = 12.0, pricedAt = now)) }

    time.pass(71.hours)
    assertThat(repository.observeCard(key(4)).first().prices?.isStale(now)).isEqualTo(false)
    runCurrent()
    assertThat(api.calls).isEmpty()

    time.pass(1.hours)
    repository.observeCard(key(4)).test {
      assertThat(awaitItem().prices?.isStale(now)).isEqualTo(true)
      assertThat(awaitItem().market).isEqualTo(12.0)
    }
    assertThat(api.calls.size).isEqualTo(1)
  }

  @Test
  fun backendModeFetchesStaleDetailsEvenWhenPricesAreNotDue() = repositoryTest(CatalogMode.Backend) { repository, dao ->
    val priced = card(4, market = 10.0, pricedAt = now, refreshNotBefore = now + 30.days)
    dao.saveCards(listOf(priced).toCatalogCards(now))
    time.pass(7.days)
    api.onGetCard = { Result.success(priced.copy(artist = "Somebody else")) }

    repository.observeCard(key(4)).test {
      assertThat(awaitItem().card.artist).isEqualTo("Mitsuhiro Arita")
      assertThat(awaitItem().card.artist).isEqualTo("Somebody else")
    }
  }

  @Test
  fun directModeFetchesAStaleCardAndItsPricesOnlyWhenAsked() = repositoryTest(CatalogMode.Direct) { repository, dao ->
    dao.saveCards(listOf(card(4, market = 10.0, pricedAt = now)).toCatalogCards(now))
    time.pass(365.days)
    api.answerBatches(time, market = 12.0)

    repository.observeCard(key(4)).test {
      val stale = awaitItem()
      assertThat(stale.details.isStale(now)).isTrue()
      assertThat(stale.prices?.isStale(now)).isEqualTo(true)
      runCurrent()
      expectNoEvents()
      assertThat(api.calls).isEmpty()

      assertThat(repository.refresh(listOf(key(4)), withPrices = true)).isEqualTo(Result.success(Unit))
      assertThat(awaitItem().market).isEqualTo(12.0)
      assertThat(api.calls.size).isEqualTo(1)
    }
  }

  @Test
  fun aFailureWithNothingStoredIsTheRequestsOwn() = repositoryTest { repository, _ ->
    api.onGetCard = { Result.failure(offline) }

    assertFailure { repository.observeCard(key(4)).first() }.isInstanceOf<OfflineException>()
  }

  @Test
  fun aFailedFetchBehindAStoredCardIsSilentAndChangesNothing() =
    repositoryTest(CatalogMode.Backend) { repository, dao ->
      dao.saveCards(listOf(card(4, market = 10.0, pricedAt = now)).toCatalogCards(now))
      val before = dao.observeCards(listOf(key(4))).first()
      time.pass(25.hours)
      api.onGetCard = { Result.failure(offline) }

      repository.observeCard(key(4)).test {
        assertThat(awaitItem().market).isEqualTo(10.0)
        runCurrent()
        expectNoEvents()
      }

      assertThat(api.calls.size).isEqualTo(1)
      assertThat(dao.observeCards(listOf(key(4))).first()).isEqualTo(before)
    }

  // Several cards

  @Test
  fun observingCardsNeverMakesACall() = repositoryTest { repository, dao ->
    dao.saveCards(listOf(card(1), card(2)).toCatalogCards(now))
    time.pass(365.days)

    val stored = repository.observeCards(listOf(key(3), key(2), key(1))).first()

    assertThat(stored.map { it.card.key }).containsExactly(key(2), key(1))
    assertThat(api.calls).isEmpty()
  }

  @Test
  fun refreshingTheSixtyCardsOfADeckMakesOneCall() = repositoryTest { repository, _ ->
    api.answerBatches(time)
    val deck = (1..60).map { key(it) }

    assertThat(repository.refresh(deck, withPrices = false).isSuccess).isTrue()
    assertThat(api.calls).containsExactly(Call.GetCards(Game.Pokemon, "en", deck.map { it.id }))
    assertThat(repository.observeCards(deck).first().size).isEqualTo(60)

    api.calls.clear()
    assertThat(repository.refresh(deck + deck, withPrices = true).isSuccess).isTrue()
    assertThat(api.calls).containsExactly(Call.GetPrices(Game.Pokemon, "en", deck.map { it.id }))
  }

  @Test
  fun aDeckWithACardThatIsNotStoredStillMakesOneCallForItsPrices() = repositoryTest { repository, dao ->
    api.answerBatches(time, market = 3.0)
    dao.saveCards((1..59).map { card(it) }.toCatalogCards(now))
    val deck = (1..60).map { key(it) }

    assertThat(repository.refresh(deck, withPrices = true).isSuccess).isTrue()

    assertThat(api.calls).containsExactly(Call.GetCards(Game.Pokemon, "en", deck.map { it.id }))
    assertThat(repository.observeCards(deck).first().map { it.market }.distinct()).containsExactly(3.0)
  }

  @Test
  fun anUnknownCardDoesNotKeepGradedPricesFromTheOthers() = repositoryTest { repository, dao ->
    api.answerBatches(time)
    val answerCards = api.onGetCards
    val answerPrices = api.onGetPrices
    api.onGetCards = { call ->
      answerCards(call.copy(ids = call.ids - "base1-2")).map { it.copy(missing = listOf("base1-2")) }
    }
    api.onGetPrices = { call ->
      answerPrices(call.copy(ids = call.ids - "base1-2")).map { it.copy(missing = listOf("base1-2")) }
    }
    val keys = listOf(key(1), key(2))
    val ids = keys.map { it.id }

    repository.refresh(keys, withPrices = true)
    repository.refresh(keys, withPrices = true)
    assertThat(api.calls).containsExactly(
      Call.GetCards(Game.Pokemon, "en", ids),
      Call.GetPrices(Game.Pokemon, "en", ids),
    )
    assertThat(dao.observeCards(keys).first().single().variants.single().graded_prices).isNotNull()

    // Once the card exists, a price answer no longer calls it missing, and the next refresh fetches it
    api.onGetCards = answerCards
    api.onGetPrices = answerPrices
    api.calls.clear()
    repository.refresh(keys, withPrices = true)
    repository.refresh(keys, withPrices = true)
    assertThat(api.calls).containsExactly(
      Call.GetPrices(Game.Pokemon, "en", ids),
      Call.GetCards(Game.Pokemon, "en", ids),
    )
    assertThat(repository.observeCards(keys).first().size).isEqualTo(2)
  }

  @Test
  fun keysAreGroupedByGameAndLanguageAndSentAHundredAtATime() = repositoryTest { repository, _ ->
    api.answerBatches(time)
    val english = (1..250).map { key(it) }
    val japanese = listOf(key(1, "ja"))

    repository.refresh(japanese + english, withPrices = false)

    assertThat(api.calls.map { (it as Call.GetCards).language to it.ids.size })
      .containsExactly("ja" to 1, "en" to 100, "en" to 100, "en" to 50)
  }

  @Test
  fun nothingToRefreshMakesNoCall() = repositoryTest { repository, _ ->
    assertThat(repository.refresh(emptyList(), withPrices = true).isSuccess).isTrue()
    assertThat(api.calls).isEmpty()
  }

  @Test
  fun aFailedBatchStopsTheRefreshAndLeavesStoredRowsIntact() = repositoryTest { repository, dao ->
    val keys = (1..250).map { key(it) }
    dao.saveCards((1..250).map { card(it, market = 10.0, pricedAt = now) }.toCatalogCards(now))
    api.answerBatches(time, market = 20.0)
    val answer = api.onGetPrices
    api.onGetPrices = { if (api.calls.size == 2) Result.failure(offline) else answer(it) }

    val result = repository.refresh(keys, withPrices = true)

    assertThat(result.exceptionOrNull()).isSameInstanceAs(offline)
    assertThat(api.calls.size).isEqualTo(2)
    val markets = repository.observeCards(keys).first().map { it.market }
    assertThat(markets).isEqualTo(List(100) { 20.0 } + List(150) { 10.0 })
  }

  // Prices

  @Test
  fun aPriceRefreshChangesNothingButPrices() = repositoryTest { repository, dao ->
    dao.saveCards(listOf(card(4, market = 10.0, pricedAt = now)).toCatalogCards(now))
    val before = dao.observeCards(listOf(key(4))).first().single()
    time.pass(25.hours)
    api.answerBatches(time, market = 12.0)

    repository.refresh(listOf(key(4)), withPrices = true)

    val after = dao.observeCards(listOf(key(4))).first().single()
    assertThat(after.card).isEqualTo(before.card.copy(headline_price = 12.0))
    assertThat(after.variants.single().graded_prices).isNotNull()
    assertThat(after.variants.single().prices_fetched_at).isEqualTo(now)
  }

  @Test
  fun onlyPricesThatAreMissingOrStaleWantARefresh() = repositoryTest(CatalogMode.Backend) { repository, dao ->
    api.answerBatches(time)
    val cards = listOf(
      card(1, market = 1.0, pricedAt = now),
      card(2, market = 1.0, pricedAt = now - 24.hours),
      card(3, market = 1.0, pricedAt = now - 24.hours, refreshNotBefore = now + 1.hours),
      card(4),
      // Fetched, and there are none
      card(5, market = null, pricedAt = now),
    )
    dao.saveCards(cards.toCatalogCards(now))
    val keys = (1..6).map { key(it) }

    assertThat(repository.observePriceRefresh(keys).first()).isEqualTo(PriceRefresh.Automatic)
    assertThat(repository.observePriceRefresh(listOf(key(1), key(3), key(5))).first()).isEqualTo(PriceRefresh.None)
    assertThat(repository.observePriceRefresh(emptyList()).first()).isEqualTo(PriceRefresh.None)
    assertThat(api.calls).isEmpty()

    assertThat(repository.refreshPrices(keys).isSuccess).isTrue()
    assertThat(api.calls).containsExactly(Call.GetCards(Game.Pokemon, "en", listOf("base1-2", "base1-4", "base1-6")))
    assertThat(repository.observePriceRefresh(keys).first()).isEqualTo(PriceRefresh.None)

    assertThat(repository.refreshPrices(keys).isSuccess).isTrue()
    assertThat(api.calls.size).isEqualTo(1)
  }

  @Test
  fun directModeOffersTheRefreshOfStalePricesAtOneCreditForEachCall() =
    repositoryTest(CatalogMode.Direct) { repository, dao ->
      api.answerBatches(time)
      val english = (1..101).map { key(it) }
      val japanese = listOf(key(1, "ja"))
      // The time that the backend's prices follow does not hold back what the user asks for
      val cards = (1..101).map { card(it, market = 1.0, pricedAt = now, refreshNotBefore = now + 72.hours) }
      dao.saveCards((cards + card(1, market = 1.0, pricedAt = now, language = "ja")).toCatalogCards(now))

      assertThat(repository.observePriceRefresh(english + japanese).first()).isEqualTo(PriceRefresh.None)
      time.pass(24.hours)
      assertThat(repository.observePriceRefresh(english + japanese).first())
        .isEqualTo(PriceRefresh.OnRequest(credits = 3))
      assertThat(repository.observePriceRefresh(english.take(100)).first())
        .isEqualTo(PriceRefresh.OnRequest(credits = 1))
      assertThat(api.calls).isEmpty()

      assertThat(repository.refreshPrices(english + japanese).isSuccess).isTrue()
      assertThat(api.calls.size).isEqualTo(3)
    }

  @Test
  fun aMissingCardAddsNoCreditsUntilAResponseReturnsIt() = repositoryTest(CatalogMode.Direct) { repository, dao ->
    api.answerBatches(time)
    val answer = api.onGetPrices
    // Stored, and since then gone from the catalog
    api.onGetPrices = { call ->
      val (missing, found) = call.ids.partition { it == "base1-101" }
      answer(call.copy(ids = found)).map { it.copy(missing = missing) }
    }
    val keys = (1..101).map { key(it) }
    dao.saveCards((1..101).map { card(it, market = 1.0, pricedAt = now) }.toCatalogCards(now))
    time.pass(24.hours)
    val offer = repository.observePriceRefresh(keys)

    assertThat(offer.first()).isEqualTo(PriceRefresh.OnRequest(credits = 2))
    repository.refreshPrices(keys)
    assertThat(offer.first()).isEqualTo(PriceRefresh.None)
    time.pass(24.hours)
    assertThat(offer.first()).isEqualTo(PriceRefresh.OnRequest(credits = 1))

    // As a page of its expansion does, with prices that are already a day old
    dao.saveCards(listOf(card(101, market = 1.0, pricedAt = now - 24.hours)).toCatalogCards(now))
    assertThat(offer.first()).isEqualTo(PriceRefresh.OnRequest(credits = 2))
  }

  /** As card detail does each time it is opened with a card that the catalog does not have. */
  @Test
  fun aMissingCardThatIsNotStoredIsAskedForOnce() = repositoryTest { repository, _ ->
    api.onGetCards = { call -> Result.success(CardBatchDto(items = emptyList(), missing = call.ids)) }

    repeat(3) { assertThat(repository.refreshPrices(listOf(key(4))).isSuccess).isTrue() }

    assertThat(api.calls).containsExactly(Call.GetCards(Game.Pokemon, "en", listOf("base1-4")))
    assertThat(repository.observePriceRefresh(listOf(key(4))).first()).isEqualTo(PriceRefresh.None)
  }

  @Test
  fun aPriceRefreshThatTheCallerLeavesIsFinishedAndNotPaidForTwice() = repositoryTest { repository, dao ->
    val answer = CompletableDeferred<Unit>()
    api.answerBatches(time)
    val cards = api.onGetCards
    api.onGetCards = { call ->
      answer.await()
      cards(call)
    }

    val screen = launch { repository.refreshPrices(listOf(key(4))) }
    runCurrent()
    screen.cancelAndJoin()
    val again = async { repository.refreshPrices(listOf(key(4))) }
    answer.complete(Unit)

    assertThat(again.await().isSuccess).isTrue()
    assertThat(api.calls.size).isEqualTo(1)
    assertThat(dao.observeCards(listOf(key(4))).first().size).isEqualTo(1)
  }

  @Test
  fun anExpansionsPricesBringAMissingCardBack() = repositoryTest(CatalogMode.Direct) { repository, dao ->
    dao.saveCards(listOf(card(4)).toCatalogCards(now))
    api.onGetPrices = { call -> Result.success(prices(emptyList(), market = 1.0, at = now).copy(missing = call.ids)) }
    api.onGetExpansionPrices = { Result.success(prices(listOf("base1-4"), market = 1.0, at = now)) }

    repository.refreshPrices(listOf(key(4)))
    assertThat(repository.observePriceRefresh(listOf(key(4))).first()).isEqualTo(PriceRefresh.None)

    repository.refreshExpansionPrices(ExpansionKey("pokemon:en:base1"))
    time.pass(24.hours)
    assertThat(repository.observePriceRefresh(listOf(key(4))).first()).isEqualTo(PriceRefresh.OnRequest(credits = 1))
  }

  @Test
  fun aSecondPriceRefreshWaitsForTheFirstAndMakesNoCall() = repositoryTest { repository, dao ->
    dao.saveCards(listOf(card(4)).toCatalogCards(now))
    val answer = CompletableDeferred<Unit>()
    api.onGetPrices = { call ->
      answer.await()
      Result.success(prices(call.ids, market = 2.0, at = now))
    }

    val refreshes = List(2) { async { repository.refreshPrices(listOf(key(4))) } }
    runCurrent()
    answer.complete(Unit)

    assertThat(refreshes.map { it.await().isSuccess }).containsExactly(true, true)
    assertThat(api.calls.size).isEqualTo(1)
  }

  @Test
  fun anExpansionsPricesTakeOneCallAndAreStoredPerVariant() = repositoryTest { repository, dao ->
    dao.saveCards((1..150).map { card(it) }.toCatalogCards(now))
    api.onGetExpansionPrices = { Result.success(prices((1..150).map { "base1-$it" }, market = 5.0, at = now)) }

    assertThat(repository.refreshExpansionPrices(ExpansionKey("pokemon:en:base1")).isSuccess).isTrue()

    assertThat(api.calls).containsExactly(Call.GetExpansionPrices(Game.Pokemon, "en", "base1"))
    val variants = dao.observeCards((1..150).map { key(it) }).first().flatMap { it.variants }
    assertThat(variants.map { it.raw_prices?.single()?.market }.distinct()).containsExactly(5.0)
    assertThat(variants.size).isEqualTo(150)
  }

  @Test
  fun aFailedExpansionPriceCallIsPassedOn() = repositoryTest { repository, _ ->
    api.onGetExpansionPrices = { Result.failure(offline) }

    assertThat(repository.refreshExpansionPrices(ExpansionKey("pokemon:en:base1")).exceptionOrNull())
      .isSameInstanceAs(offline)
  }

  // The user database

  @Test
  fun refreshingACardNeverTouchesTheUserDatabase() = repositoryTest { repository, dao ->
    val driver = createTestDriver(UserDatabase.Schema, name = "user-test.db")
    try {
      val users = object : UserDatabaseComponent {}.provideUserDatabase(UserDatabaseDriver(driver))
      val stored = listOf(card(4)).toCatalogCards(now)
      dao.saveCards(stored)
      users.ensureSnapshot(checkNotNull(stored.single().toCard()), now)
      fun snapshots() = users.userCardQueries.selectByKey(key(4)).executeAsList()
      val before = snapshots()
      time.pass(365.days)
      api.answerBatches(time)

      repository.refresh(listOf(key(4)), withPrices = false)
      repository.refresh(listOf(key(4)), withPrices = true)

      assertThat(api.calls.size).isEqualTo(2)
      assertThat(before.size).isEqualTo(1)
      assertThat(snapshots()).isEqualTo(before)
    } finally {
      driver.close()
    }
  }

  @Test
  fun whatTheUserAsksForIsSentAlsoAfterAFailureThatWasPaidFor() = repositoryTest(CatalogMode.Direct) { repository, _ ->
    api.remembersFailures = true
    val requests = listOf<suspend () -> Result<Unit>>(
      { repository.refresh(listOf(key(4)), withPrices = false) },
      { repository.refreshPrices(listOf(key(5))) },
      { repository.refreshExpansionPrices(ExpansionKey("pokemon:en:base1")) },
    )
    api.onGetCards = { Result.failure(offline) }
    api.onGetExpansionPrices = { Result.failure(offline) }
    for (request in requests) {
      api.calls.clear()
      repeat(2) { assertThat(request().isFailure).isTrue() }
      assertThat(api.calls.size).isEqualTo(1)

      assertThat(askedByUser { request() }.isFailure).isTrue()
      assertThat(api.calls.size).isEqualTo(2)
    }
  }

  /** Runs [block] once for each of [modes], with a new database. */
  private fun repositoryTest(
    vararg modes: CatalogMode = CatalogMode.entries.toTypedArray(),
    block: suspend TestScope.(CatalogCardRepository, CatalogDao) -> Unit,
  ) = modes.forEach { mode ->
    api.calls.clear()
    time.now = LocalDateTime(2026, 12, 1, 0, 0)
    testCatalog { dao -> block(StoreCatalogCardRepository(api, dao, mode, time, backgroundScope), dao) }
  }
}
