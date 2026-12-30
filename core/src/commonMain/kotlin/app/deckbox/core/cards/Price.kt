package app.deckbox.core.cards

import kotlinx.serialization.Serializable

/**
 * A price of a variant, ungraded or graded. Design 0001, section 6.
 *
 * Stored as two JSON lists per variant, one of [Raw] and one of [Graded], so the stored form has no discriminator.
 */
@Serializable
sealed interface Price {
  /** Scrydex's calculated current value. */
  val market: Double?
  val low: Double?

  /** As delivered, for example `USD` or `JPY`. Prices are never converted. */
  val currency: String
  val trends: PriceTrends?
  val isPerfect: Boolean
  val isSigned: Boolean
  val isError: Boolean

  /**
   * A price for an ungraded card.
   *
   * @property condition NM, LP, MP, HP or DM
   */
  @Serializable
  data class Raw(
    val condition: String,
    override val market: Double?,
    override val low: Double?,
    override val currency: String,
    override val trends: PriceTrends? = null,
    override val isPerfect: Boolean = false,
    override val isSigned: Boolean = false,
    override val isError: Boolean = false,
  ) : Price

  /**
   * A price for a graded card.
   *
   * @property company the grading company, such as PSA
   * @property grade as delivered, such as `10` or `9.5`
   */
  @Serializable
  data class Graded(
    val company: String,
    val grade: String,
    override val market: Double?,
    override val low: Double?,
    val mid: Double?,
    val high: Double?,
    override val currency: String,
    override val trends: PriceTrends? = null,
    override val isPerfect: Boolean = false,
    override val isSigned: Boolean = false,
    override val isError: Boolean = false,
  ) : Price
}

/**
 * Changes in a price over fixed windows, delivered with the price. Design 0001, section 6.
 *
 * The design names this type without its shape. The windows are those `CONTEXT.md` lists for "Price trend", and
 * each entry has the two numbers in Scrydex's documented response.
 */
@Serializable
data class PriceTrends(
  val days1: PriceTrend? = null,
  val days7: PriceTrend? = null,
  val days14: PriceTrend? = null,
  val days30: PriceTrend? = null,
  val days90: PriceTrend? = null,
  val days180: PriceTrend? = null,
)

/** The change in a price over one window of [PriceTrends], as an amount and as a percentage. */
@Serializable
data class PriceTrend(
  val priceChange: Double?,
  val percentChange: Double?,
)
