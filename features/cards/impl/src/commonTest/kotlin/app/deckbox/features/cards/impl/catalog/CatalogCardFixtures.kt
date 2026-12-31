package app.deckbox.features.cards.impl.catalog

import app.deckbox.backend.contract.CardBatchDto
import app.deckbox.backend.contract.CardDto
import app.deckbox.backend.contract.GradedPriceDto
import app.deckbox.backend.contract.PageDto
import app.deckbox.backend.contract.PricesDto
import app.deckbox.backend.contract.RawPriceDto
import app.deckbox.backend.contract.VariantDto
import app.deckbox.backend.contract.VariantPricesDto
import app.deckbox.common.test.time.FakeFatherTime
import app.deckbox.core.cards.CardKey
import app.deckbox.core.time.nowInstant
import app.deckbox.features.cards.api.catalog.StoredCard
import app.deckbox.network.test.CatalogFixtures
import app.deckbox.network.test.FakeCatalogApi
import kotlin.time.Duration
import kotlin.time.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

/** Card `base1-[number]`, with one variant that has a near-mint price of [market], or whose prices are left out. */
internal fun card(
  number: Int,
  market: Double? = null,
  pricedAt: Instant? = null,
  refreshNotBefore: Instant? = null,
  language: String = "en",
): CardDto = CatalogFixtures.CardsPage.value.items.first().copy(
  id = "base1-$number",
  language = language,
  number = "$number",
  variants = listOf(
    VariantDto(
      name = "holofoil",
      rawPrices = pricedAt?.let { listOfNotNull(market?.let(::nearMint)) },
      pricesFetchedAt = pricedAt,
      nextPriceRefreshNotBefore = refreshNotBefore,
    ),
  ),
)

internal fun nearMint(market: Double) = RawPriceDto("NM", low = null, market = market, currency = "USD")

internal val psa10 = GradedPriceDto("PSA", "10", low = null, mid = null, high = null, market = 500.0, currency = "USD")

/** Prices of [market] for the one variant of each of [ids]. */
internal fun prices(ids: Iterable<String>, market: Double, at: Instant) = PricesDto(
  cards = ids.associateWith { mapOf("holofoil" to VariantPricesDto(listOf(nearMint(market)), listOf(psa10), at)) },
)

internal fun key(number: Int, language: String = "en") = CardKey("pokemon:$language:base1-$number")

internal fun page(page: Int, numbers: IntRange, total: Int, next: Int?, at: Instant) = PageDto(
  items = numbers.map { card(it, market = 1.0, pricedAt = at) },
  page = page,
  pageSize = 100,
  count = numbers.count(),
  totalCount = total,
  nextPage = next,
)

/** Answers both batch calls with cards and prices as of [time]. */
internal fun FakeCatalogApi.answerBatches(time: FakeFatherTime, market: Double = 1.0) {
  onGetCards = { call ->
    val now = time.nowInstant()
    val items = call.ids.map { card(it.removePrefix("base1-").toInt(), market, now, language = call.language) }
    Result.success(CardBatchDto(items))
  }
  onGetPrices = { call -> Result.success(prices(call.ids, market, time.nowInstant())) }
}

internal fun FakeFatherTime.pass(duration: Duration) {
  now = (nowInstant() + duration).toLocalDateTime(TimeZone.UTC)
}

internal val StoredCard.market: Double? get() = card.variants.single().rawPrices?.singleOrNull()?.market

internal class OfflineException : Exception("offline")
