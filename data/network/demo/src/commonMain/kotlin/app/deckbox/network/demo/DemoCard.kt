package app.deckbox.network.demo

import app.deckbox.backend.contract.CardDto
import app.deckbox.backend.contract.ExpansionDto
import app.deckbox.backend.contract.GradedPriceDto
import app.deckbox.backend.contract.RawPriceDto
import app.deckbox.backend.contract.TrendDto
import app.deckbox.backend.contract.TrendsDto
import app.deckbox.backend.contract.VariantPricesDto
import kotlin.math.roundToLong
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant

internal class DemoExpansion(val expansion: ExpansionDto, val cards: List<DemoCard>)

/**
 * A card and what it costs.
 *
 * @property card without prices
 * @property price the near-mint price of the first variant. Later variants cost more, or on every fifth card have no
 * prices. Null when nobody sells the card.
 */
internal class DemoCard(val card: CardDto, private val price: Double?, private val currency: String) {

  /** Of the prices that come with the card. Every third card has stale ones. */
  private val pricesAge: Duration = if ((card.sortOrder ?: 0) % 3 == 0) 3.days else 2.hours

  /** What a search by price sorts on: the near-mint price of the first priced variant. */
  val nearMintPrice: Double? get() = price?.let(::rounded)

  /** @param refreshedAt when its prices were last given on their own, by [newPrices] */
  fun toDto(now: Instant, refreshedAt: Instant?, withGraded: Boolean = false): CardDto = card.copy(
    variants = card.variants.mapIndexed { index, variant ->
      val prices = pricesOf(index, fetchedAt = refreshedAt ?: (now - pricesAge))
      variant.copy(
        rawPrices = prices.rawPrices,
        gradedPrices = prices.gradedPrices.takeIf { withGraded },
        pricesFetchedAt = prices.pricesFetchedAt,
        nextPriceRefreshNotBefore = prices.nextPriceRefreshNotBefore,
      )
    },
  )

  /** Raw and graded prices by variant, as if fetched [now]. */
  fun newPrices(now: Instant): Map<String, VariantPricesDto> =
    card.variants.mapIndexed { index, variant -> variant.name to pricesOf(index, fetchedAt = now) }.toMap()

  private fun pricesOf(variantIndex: Int, fetchedAt: Instant): VariantPricesDto {
    val isForSale = variantIndex == 0 || (card.sortOrder ?: 0) % 5 != 0
    val market = price?.takeIf { isForSale }?.let { it * (1 + variantIndex) }
    return VariantPricesDto(
      rawPrices = market?.let(::rawPrices).orEmpty(),
      gradedPrices = market?.takeIf { isWorthGrading(it) }?.let(::gradedPrices).orEmpty(),
      pricesFetchedAt = fetchedAt,
      nextPriceRefreshNotBefore = fetchedAt + 24.hours,
    )
  }

  private fun rawPrices(market: Double) = listOf(
    RawPriceDto(
      condition = "NM",
      low = rounded(market * 0.8),
      market = rounded(market),
      currency = currency,
      trends = TrendsDto(days7 = TrendDto(priceChange = rounded(market * 0.05), percentChange = 5.0)),
    ),
    RawPriceDto(condition = "LP", low = rounded(market * 0.6), market = rounded(market * 0.75), currency = currency),
    // Listed, but with no figures
    RawPriceDto(condition = "DM", low = null, market = null, currency = currency),
  )

  private fun gradedPrices(market: Double) = listOf("10" to 4.0, "9" to 1.8).map { (grade, factor) ->
    GradedPriceDto(
      company = "PSA",
      grade = grade,
      low = rounded(market * factor * 0.9),
      mid = rounded(market * factor),
      high = rounded(market * factor * 1.2),
      market = rounded(market * factor),
      currency = currency,
    )
  }

  private fun isWorthGrading(market: Double) = market >= if (currency == YEN) 1_000.0 else 10.0

  private fun rounded(amount: Double): Double =
    if (currency == YEN) amount.roundToLong().toDouble() else (amount * 100).roundToLong() / 100.0
}

internal const val DOLLAR = "USD"
internal const val YEN = "JPY"
