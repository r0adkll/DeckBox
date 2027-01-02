package app.deckbox.backend.scrydex.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * A variant of a card with its prices.
 *
 * @property name a key, so it is kept as sent: one is known to end with a space
 * @property prices empty when there are none. One variant can have rows in JPY and in USD for the same condition.
 */
@Serializable
data class ScrydexVariant(
  val name: String? = null,
  val images: LooseList<ScrydexImage> = emptyList(),
  val prices: LooseList<ScrydexPrice> = emptyList(),
)

/**
 * One price row, of a raw or of a graded card.
 *
 * @property type `raw` or `graded`
 * @property condition of a raw card: NM, LP, MP, HP or DM
 * @property company that graded the card, such as `PSA`
 * @property mid for a graded card, as is [high]. Raw rows can have both, and nothing reads them there.
 */
@Serializable
data class ScrydexPrice(
  val type: String? = null,
  val condition: String? = null,
  val company: String? = null,
  val grade: String? = null,
  val isPerfect: Boolean = false,
  val isSigned: Boolean = false,
  val isError: Boolean = false,
  val low: LooseDouble = null,
  val mid: LooseDouble = null,
  val high: LooseDouble = null,
  val market: LooseDouble = null,
  val currency: String? = null,
  val trends: Trends? = null,
) {
  /** From the docs: the Starter plan gets none. */
  @Serializable
  data class Trends(
    @SerialName("days_1") val days1: Trend? = null,
    @SerialName("days_7") val days7: Trend? = null,
    @SerialName("days_14") val days14: Trend? = null,
    @SerialName("days_30") val days30: Trend? = null,
    @SerialName("days_90") val days90: Trend? = null,
    @SerialName("days_180") val days180: Trend? = null,
  )

  @Serializable
  data class Trend(
    val priceChange: LooseDouble = null,
    val percentChange: LooseDouble = null,
  )
}
