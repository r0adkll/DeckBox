package app.deckbox.features.boosterpacks.impl.user

import app.cash.turbine.test
import app.deckbox.backend.contract.CardBatchDto
import app.deckbox.backend.contract.CardDto
import app.deckbox.backend.contract.RawPriceDto
import app.deckbox.backend.contract.VariantDto
import app.deckbox.common.test.db.TestDatabases
import app.deckbox.common.test.db.testDatabases
import app.deckbox.common.test.time.FakeFatherTime
import app.deckbox.core.catalog.CatalogMode
import app.deckbox.core.games.Game
import app.deckbox.core.model.stack
import app.deckbox.core.pricing.Money
import app.deckbox.core.pricing.PriceRefresh
import app.deckbox.core.time.nowInstant
import app.deckbox.db.mapping.toCard
import app.deckbox.db.mapping.toCatalogCards
import app.deckbox.features.boosterpacks.api.user.UserBoosterPackRepository
import app.deckbox.features.cards.impl.catalog.StoreCatalogCardRepository
import app.deckbox.network.test.CatalogFixtures
import app.deckbox.network.test.FakeCatalogApi
import app.deckbox.network.test.FakeCatalogApi.Call
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isSameInstanceAs
import assertk.assertions.isTrue
import kotlin.test.Test
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

/** Design 0004, section 3 and Appendix B, over both real databases and the real catalog repository. */
@OptIn(ExperimentalCoroutinesApi::class)
class UserBoosterPackPriceRefreshTest {

  private val api = FakeCatalogApi()
  private val time = FakeFatherTime()
  private val now get() = time.nowInstant()
  private val ids = (1..60).map { "base1-$it" }

  @Test
  fun aPackOfSixtyCardsThatAreNotLoadedMakesOneCallAndThenHasAValue() = packTest { repository, _ ->
    answerWith(market = 0.5)
    val id = repository.packOf(ids)

    repository.observeValue(id).test {
      assertThat(awaitItem().notLoadedCards).isEqualTo(60)
      assertThat(repository.observePriceRefresh(id).first()).isEqualTo(PriceRefresh.Automatic)
      assertThat(api.calls).isEmpty()

      assertThat(repository.refreshPrices(id).isSuccess).isTrue()

      assertThat(awaitItem().subtotals.single().money).isEqualTo(Money(3_000, "USD"))
    }
    assertThat(api.calls).containsExactly(Call.GetCards(Game.Pokemon, "en", ids))
    assertThat(repository.observePriceRefresh(id).first()).isEqualTo(PriceRefresh.None)
  }

  @Test
  fun aFailedRefreshKeepsTheStoredPrices() = packTest { repository, databases ->
    databases.catalog.saveCards(listOf(card(ids[0], market = 1.25, at = now)).toCatalogCards(now))
    val id = repository.packOf(ids.take(2))
    val before = repository.observeValue(id).first()
    val offline = Exception("offline")
    api.onGetCards = { Result.failure(offline) }

    assertThat(repository.refreshPrices(id).exceptionOrNull()).isSameInstanceAs(offline)

    assertThat(before.subtotals.single().money).isEqualTo(Money(125, "USD"))
    assertThat(repository.observeValue(id).first()).isEqualTo(before)
    assertThat(api.calls).containsExactly(Call.GetCards(Game.Pokemon, "en", listOf(ids[1])))
  }

  @Test
  fun directModeMakesNoCallUntilAsked() = packTest(CatalogMode.Direct) { repository, databases ->
    answerWith(market = 2.0)
    databases.catalog.saveCards(ids.map { card(it, market = 1.0, at = now) }.toCatalogCards(now))
    val id = repository.packOf(ids)
    pass(365.days)

    assertThat(repository.observePriceRefresh(id).first()).isEqualTo(PriceRefresh.OnRequest(credits = 1))
    assertThat(repository.observeValue(id).first().stalePrices).isEqualTo(60)
    runCurrent()
    assertThat(api.calls).isEmpty()

    assertThat(repository.refreshPrices(id).isSuccess).isTrue()
    assertThat(api.calls.size).isEqualTo(1)
    assertThat(repository.observeValue(id).first().stalePrices).isEqualTo(0)
  }

  @Test
  fun backendModeWaitsForTheNextPriceRefresh() = packTest { repository, databases ->
    answerWith(market = 2.0)
    val card = card(ids[0], market = 1.0, at = now, refreshNotBefore = now + 72.hours)
    databases.catalog.saveCards(listOf(card).toCatalogCards(now))
    val id = repository.packOf(ids.take(1))

    pass(71.hours)
    assertThat(repository.observePriceRefresh(id).first()).isEqualTo(PriceRefresh.None)
    assertThat(repository.refreshPrices(id).isSuccess).isTrue()
    assertThat(api.calls).isEmpty()

    pass(1.hours)
    assertThat(repository.observePriceRefresh(id).first()).isEqualTo(PriceRefresh.Automatic)
  }

  private fun packTest(
    mode: CatalogMode = CatalogMode.Backend,
    block: suspend TestScope.(UserBoosterPackRepository, TestDatabases) -> Unit,
  ) = testDatabases { databases ->
    val catalog = StoreCatalogCardRepository(api, databases.catalog, mode, time, backgroundScope)
    block(DatabaseUserBoosterPackRepository(databases.userReader, databases.userWriter, catalog, time), databases)
  }

  private suspend fun UserBoosterPackRepository.packOf(ids: List<String>): String {
    val id = createDraft(Game.Pokemon)
    addCards(id, ids.map { card(it).toCard().stack(1) })
    return id
  }

  private fun answerWith(market: Double) {
    api.onGetCards = { call -> Result.success(CardBatchDto(call.ids.map { card(it, market, at = now) })) }
  }

  /** A card with one variant, whose prices were never fetched if [at] is null. */
  private fun card(
    id: String,
    market: Double = 1.0,
    at: Instant? = null,
    refreshNotBefore: Instant? = null,
  ): CardDto = CatalogFixtures.CardsPage.value.items.first().copy(
    id = id,
    number = id.substringAfter('-'),
    variants = listOf(
      VariantDto(
        name = "normal",
        rawPrices = at?.let { listOf(RawPriceDto("NM", low = null, market = market, currency = "USD")) },
        pricesFetchedAt = at,
        nextPriceRefreshNotBefore = refreshNotBefore,
      ),
    ),
  )

  private fun pass(duration: Duration) {
    time.now = (now + duration).toLocalDateTime(TimeZone.UTC)
  }
}
