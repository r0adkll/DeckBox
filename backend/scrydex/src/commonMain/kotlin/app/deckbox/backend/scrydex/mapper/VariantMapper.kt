package app.deckbox.backend.scrydex.mapper

import app.deckbox.backend.contract.GradedPriceDto
import app.deckbox.backend.contract.RawPriceDto
import app.deckbox.backend.contract.TrendDto
import app.deckbox.backend.contract.TrendsDto
import app.deckbox.backend.contract.VariantDto
import app.deckbox.backend.scrydex.dto.ScrydexPrice
import app.deckbox.backend.scrydex.dto.ScrydexVariant
import kotlin.time.Instant

/**
 * Null without a name, which is its key. The name is as sent, spaces included.
 *
 * @param pricesFetchedAt null if the answer has no prices, and then the lists are absent
 * @param hasGradedPrices whether the plan has them, so that none means none and not unknown
 */
internal fun ScrydexVariant.toVariantDto(
  pricesFetchedAt: Instant?,
  nextPriceRefreshNotBefore: Instant?,
  hasGradedPrices: Boolean,
): VariantDto? {
  val variant = VariantDto(name = name ?: return null, images = images.mapNotNull { it.toDto() })
  if (pricesFetchedAt == null) return variant
  return variant.copy(
    rawPrices = prices.filter { it.type == "raw" }.mapNotNull { it.toRaw() },
    gradedPrices = prices.filter { it.type == "graded" }.mapNotNull { it.toGraded() }
      .takeIf { hasGradedPrices || it.isNotEmpty() },
    pricesFetchedAt = pricesFetchedAt,
    nextPriceRefreshNotBefore = nextPriceRefreshNotBefore,
  )
}

/** Null without a part of its key: the condition and the currency. */
private fun ScrydexPrice.toRaw(): RawPriceDto? {
  return RawPriceDto(
    condition = condition ?: return null,
    low = low,
    market = market,
    currency = currency ?: return null,
    isPerfect = isPerfect,
    isSigned = isSigned,
    isError = isError,
    trends = trends?.toDto(),
  )
}

/** Null without a part of its key, or without a currency. */
private fun ScrydexPrice.toGraded(): GradedPriceDto? {
  return GradedPriceDto(
    company = company ?: return null,
    grade = grade ?: return null,
    low = low,
    mid = mid,
    high = high,
    market = market,
    currency = currency ?: return null,
    isPerfect = isPerfect,
    isSigned = isSigned,
    isError = isError,
    trends = trends?.toDto(),
  )
}

private fun ScrydexPrice.Trends.toDto() = TrendsDto(
  days1 = days1?.toDto(),
  days7 = days7?.toDto(),
  days14 = days14?.toDto(),
  days30 = days30?.toDto(),
  days90 = days90?.toDto(),
  days180 = days180?.toDto(),
)

private fun ScrydexPrice.Trend.toDto() = TrendDto(priceChange, percentChange)
