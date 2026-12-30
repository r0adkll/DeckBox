package app.deckbox.backend.contract

import kotlinx.datetime.Instant
import kotlinx.serialization.Serializable

/**
 * A price for an ungraded card. Design 0002, "Prices on the wire" and Appendix F.
 *
 * @property condition NM, LP, MP, HP or DM
 * @property currency as delivered, for example `USD` or `JPY`
 */
@Serializable
data class RawPriceDto(
  val condition: String,
  val low: Double?,
  val market: Double?,
  val currency: String,
  val isPerfect: Boolean = false,
  val isSigned: Boolean = false,
  val isError: Boolean = false,
  val trends: TrendsDto? = null,
)

/**
 * A price for a graded card. Design 0002, "Prices on the wire" and Appendix F.
 *
 * @property company the grading company, such as PSA
 * @property grade as delivered, such as `10` or `9.5`
 */
@Serializable
data class GradedPriceDto(
  val company: String,
  val grade: String,
  val low: Double?,
  val mid: Double?,
  val high: Double?,
  val market: Double?,
  val currency: String,
  val isPerfect: Boolean = false,
  val isSigned: Boolean = false,
  val isError: Boolean = false,
  val trends: TrendsDto? = null,
)

/** Changes in a price over fixed windows. Every window is optional. Design 0002, Appendix F. */
@Serializable
data class TrendsDto(
  val days1: TrendDto? = null,
  val days7: TrendDto? = null,
  val days14: TrendDto? = null,
  val days30: TrendDto? = null,
  val days90: TrendDto? = null,
  val days180: TrendDto? = null,
)

/** The change in a price over one window of [TrendsDto], as an amount and as a percentage. */
@Serializable
data class TrendDto(
  val priceChange: Double? = null,
  val percentChange: Double? = null,
)

/**
 * The prices of many cards: the response of the expansion prices and price batch routes. Design 0002, Appendix F.
 *
 * @property cards by card id, then by variant name
 * @property missing requested ids that are unknown; price batch only
 */
@Serializable
data class PricesDto(
  val cards: Map<String, Map<String, VariantPricesDto>>,
  val missing: List<String> = emptyList(),
)

/** The price properties of [VariantDto], with the same rules. Design 0002, Appendix F. */
@Serializable
data class VariantPricesDto(
  val rawPrices: List<RawPriceDto>? = null,
  val gradedPrices: List<GradedPriceDto>? = null,
  val pricesFetchedAt: Instant? = null,
  val nextPriceRefreshNotBefore: Instant? = null,
)
