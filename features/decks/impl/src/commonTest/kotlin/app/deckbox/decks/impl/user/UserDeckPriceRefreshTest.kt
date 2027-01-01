package app.deckbox.decks.impl.user

import app.cash.turbine.test
import app.deckbox.backend.contract.CardBatchDto
import app.deckbox.backend.contract.CardDto
import app.deckbox.backend.contract.PricesDto
import app.deckbox.backend.contract.RawPriceDto
import app.deckbox.backend.contract.VariantPricesDto
import app.deckbox.common.test.db.TestDatabases
import app.deckbox.common.test.db.testDatabases
import app.deckbox.core.cards.stack
import app.deckbox.core.catalog.CatalogMode
import app.deckbox.core.games.Game
import app.deckbox.core.pricing.Money
import app.deckbox.core.pricing.PriceRefresh
import app.deckbox.core.pricing.Valuation
import app.deckbox.db.mapping.toCard
import app.deckbox.features.decks.api.user.UserDeckRepository
import app.deckbox.network.test.FakeCatalogApi.Call
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isSameInstanceAs
import assertk.assertions.isTrue
import kotlin.test.Test
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent

/** Design 0004, section 3 and Appendix B. */
@OptIn(ExperimentalCoroutinesApi::class)
class UserDeckPriceRefreshTest : UserDeckTestCase() {

  private val sixtyCards = (1..60).map { cardDto("sv3-$it", "Card $it", "Pokémon", "Basic") }
  private val ids = sixtyCards.map { it.id }

  @Test
  fun aDeckOfSixtyCardsThatAreNotLoadedMakesOneCall() = refreshTest { repository, _ ->
    answerWith(market = 0.5)
    val id = repository.importDeck(sixtyCards)

    assertThat(repository.observeValue(id).first()).isEqualTo(notLoaded(60))
    assertThat(repository.observePriceRefresh(id).first()).isEqualTo(PriceRefresh.Automatic)
    assertThat(api.calls).isEmpty()

    assertThat(repository.refreshPrices(id).isSuccess).isTrue()

    assertThat(api.calls).containsExactly(Call.GetCards(Game.Pokemon, "en", ids))
    repository.observeValue(id).first().let {
      assertThat(it.subtotals.single().money).isEqualTo(Money(3_000, "USD"))
      assertThat(it.pricedCards).isEqualTo(60)
    }
    assertThat(repository.observePriceRefresh(id).first()).isEqualTo(PriceRefresh.None)
  }

  @Test
  fun theCardsOfEveryBoardAreRefreshedTogetherAndOnce() = refreshTest { repository, _ ->
    answerWith(market = 0.5)
    val id = repository.importDeck(listOf(charmander))
    repository.addCards(id, listOf(charmander.toCard().stack(1), switch.toCard().stack(2)), board = "sideboard")

    repository.refreshPrices(id)

    assertThat(api.calls).containsExactly(Call.GetCards(Game.Pokemon, "en", listOf(charmander.id, switch.id)))
  }

  @Test
  fun theValueFollowsThePricesAsTheyLand() = refreshTest { repository, _ ->
    val japanese = cardDto("sv3_ja-66", "Charizard ex", "Pokémon", "Basic").copy(language = "ja")
    val id = repository.importDeck(listOf(charmander, japanese))
    val second = CompletableDeferred<Unit>()
    api.onGetCards = { call ->
      if (call.language == "ja") second.await()
      val card = if (call.language == "ja") japanese else charmander
      Result.success(CardBatchDto(listOf(card.priced(1.0, at = now))))
    }

    repository.observeValue(id).test {
      assertThat(awaitItem().notLoadedCards).isEqualTo(2)
      val refresh = async { repository.refreshPrices(id) }

      awaitItem().let {
        assertThat(it.pricedCards).isEqualTo(1)
        assertThat(it.notLoadedCards).isEqualTo(1)
      }
      runCurrent()
      expectNoEvents()

      second.complete(Unit)
      assertThat(awaitItem().notLoadedCards).isEqualTo(0)
      assertThat(refresh.await().isSuccess).isTrue()
    }
    assertThat(api.calls.size).isEqualTo(2)
  }

  @Test
  fun aFailedRefreshKeepsTheStoredPricesAndIsNotRepeated() = refreshTest { repository, databases ->
    databases.saveToCatalog(charmander.priced(1.25, at = now))
    val id = repository.importDeck(listOf(charmander, switch))
    pass(25.hours)
    val offline = Exception("offline")
    api.onGetCards = { Result.failure(offline) }

    repository.observeValue(id).test {
      val before = awaitItem()
      assertThat(before.subtotals.single().money).isEqualTo(Money(125, "USD"))

      assertThat(repository.refreshPrices(id).exceptionOrNull()).isSameInstanceAs(offline)

      runCurrent()
      expectNoEvents()
      assertThat(repository.observeValue(id).first()).isEqualTo(before)
    }
    assertThat(api.calls.size).isEqualTo(1)
    // So that the user can try again
    assertThat(repository.observePriceRefresh(id).first()).isEqualTo(PriceRefresh.Automatic)
  }

  @Test
  fun pricesThatTheAnswerLeavesOutStayAsTheyWere() = refreshTest { repository, databases ->
    databases.saveToCatalog(charmander.priced(1.25, at = now), switch.priced(0.5, at = now))
    val id = repository.importDeck(listOf(charmander, switch))
    pass(25.hours)
    api.onGetPrices = { Result.success(pricesOf(listOf(switch.id), market = 0.75, at = now)) }

    assertThat(repository.refreshPrices(id).isSuccess).isTrue()

    assertThat(api.calls).containsExactly(Call.GetPrices(Game.Pokemon, "en", listOf(charmander.id, switch.id)))
    assertThat(repository.observeValue(id).first().subtotals.single().money).isEqualTo(Money(200, "USD"))
  }

  @Test
  fun directModeMakesNoCallUntilAsked() = refreshTest(CatalogMode.Direct) { repository, databases ->
    answerWith(market = 2.0)
    databases.saveToCatalog(*sixtyCards.map { it.priced(1.0, at = now) }.toTypedArray())
    val id = repository.importDeck(sixtyCards)
    pass(365.days)

    repository.observePriceRefresh(id).test {
      assertThat(awaitItem()).isEqualTo(PriceRefresh.OnRequest(credits = 1))
      assertThat(repository.observeValue(id).first().stalePrices).isEqualTo(60)
      repository.observeContents(id).first()
      runCurrent()
      assertThat(api.calls).isEmpty()

      assertThat(repository.refreshPrices(id).isSuccess).isTrue()
      assertThat(awaitItem()).isEqualTo(PriceRefresh.None)
    }
    assertThat(api.calls.size).isEqualTo(1)
    assertThat(repository.observeValue(id).first().subtotals.single().money).isEqualTo(Money(12_000, "USD"))
  }

  @Test
  fun directModeOffersToLoadWhatIsNotStored() = refreshTest(CatalogMode.Direct) { repository, _ ->
    val id = repository.importDeck(sixtyCards)

    assertThat(repository.observePriceRefresh(id).first()).isEqualTo(PriceRefresh.OnRequest(credits = 1))
    assertThat(repository.observeValue(id).first()).isEqualTo(notLoaded(60))
    assertThat(api.calls).isEmpty()
  }

  @Test
  fun backendModeWaitsForTheNextPriceRefreshOfEachVariant() = refreshTest { repository, databases ->
    databases.saveToCatalog(
      charmander.priced(1.0, at = now).refreshedNotBefore(now + 72.hours),
      switch.priced(1.0, at = now).refreshedNotBefore(now + 30.hours),
    )
    val id = repository.importDeck(listOf(charmander, switch))

    pass(29.hours)
    assertThat(repository.observePriceRefresh(id).first()).isEqualTo(PriceRefresh.None)
    assertThat(repository.refreshPrices(id).isSuccess).isTrue()
    assertThat(api.calls).isEmpty()

    pass(1.hours)
    answerWith(market = 2.0)
    assertThat(repository.observePriceRefresh(id).first()).isEqualTo(PriceRefresh.Automatic)
    assertThat(repository.refreshPrices(id).isSuccess).isTrue()
    assertThat(api.calls).containsExactly(Call.GetPrices(Game.Pokemon, "en", listOf(switch.id)))
  }

  @Test
  fun aCardReportedMissingIsAskedForOnceInBackendMode() = refreshTest { repository, _ ->
    answerWith(market = 1.0, missing = switch.id)
    val id = repository.importDeck(listOf(charmander, switch))

    // As a builder does, opened twice
    repeat(2) {
      if (repository.observePriceRefresh(id).first() == PriceRefresh.Automatic) repository.refreshPrices(id)
    }
    assertThat(repository.refreshPrices(id).isSuccess).isTrue()

    assertThat(api.calls).containsExactly(Call.GetCards(Game.Pokemon, "en", listOf(charmander.id, switch.id)))
    repository.observeValue(id).first().let {
      assertThat(it.notLoadedCards).isEqualTo(0)
      assertThat(it.missingCards).isEqualTo(1)
    }

    // The others are still refreshed, without it
    pass(24.hours)
    repository.refreshPrices(id)
    assertThat(api.calls.last()).isEqualTo(Call.GetPrices(Game.Pokemon, "en", listOf(charmander.id)))
  }

  @Test
  fun aCardReportedMissingIsNoLongerOfferedInDirectMode() = refreshTest(CatalogMode.Direct) { repository, _ ->
    answerWith(market = 1.0, missing = switch.id)
    val id = repository.importDeck(listOf(switch))

    // Nothing is stored, so only the report itself can change the offer
    repository.observePriceRefresh(id).test {
      assertThat(awaitItem()).isEqualTo(PriceRefresh.OnRequest(credits = 1))
      repository.refreshPrices(id)
      assertThat(awaitItem()).isEqualTo(PriceRefresh.None)
    }

    repository.refreshPrices(id)
    assertThat(api.calls.size).isEqualTo(1)
  }

  @Test
  fun addingACardThatIsNotLoadedWantsARefresh_andADeckWithoutCardsNone() = refreshTest { repository, databases ->
    databases.saveToCatalog(charmander.priced(1.0, at = now))
    val id = repository.createDraft(Game.Pokemon)

    repository.observePriceRefresh(id).test {
      assertThat(awaitItem()).isEqualTo(PriceRefresh.None)
      assertThat(repository.refreshPrices(id).isSuccess).isTrue()

      repository.addCards(id, listOf(charmander.toCard().stack(1)))
      runCurrent()
      expectNoEvents()

      repository.addCards(id, listOf(switch.toCard().stack(1)))
      assertThat(awaitItem()).isEqualTo(PriceRefresh.Automatic)
    }
    assertThat(repository.refreshPrices("unknown").isSuccess).isTrue()
    assertThat(api.calls).isEmpty()
  }

  private fun refreshTest(
    mode: CatalogMode = CatalogMode.Backend,
    block: suspend TestScope.(UserDeckRepository, TestDatabases) -> Unit,
  ) = testDatabases { databases -> block(repository(databases, mode = mode), databases) }

  private suspend fun UserDeckRepository.importDeck(cards: List<CardDto>): String =
    import(Game.Pokemon, "Deck", cards.map { it.toCard().stack(1) })

  /** Answers both batch calls for the cards of these tests with a price of [market] as of the time of the call. */
  private fun answerWith(market: Double, missing: String? = null) {
    val cards = (sixtyCards + charmander + switch).associateBy { it.id }
    api.onGetCards = { call ->
      val found = (call.ids - setOfNotNull(missing)).map { cards.getValue(it).priced(market, at = now) }
      Result.success(CardBatchDto(found, missing = call.ids.filter { it == missing }))
    }
    api.onGetPrices = { call -> Result.success(pricesOf(call.ids, market, at = now)) }
  }

  private fun pricesOf(ids: List<String>, market: Double, at: Instant) = PricesDto(
    cards = ids.associateWith {
      mapOf("normal" to VariantPricesDto(listOf(RawPriceDto("NM", null, market, "USD")), pricesFetchedAt = at))
    },
  )

  private fun CardDto.refreshedNotBefore(time: Instant) =
    copy(variants = variants.map { it.copy(nextPriceRefreshNotBefore = time) })

  private fun notLoaded(cards: Int) = Valuation(emptyList(), 0, 0, notLoadedCards = cards, 0, 0, null)
}
