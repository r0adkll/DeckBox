package app.deckbox.core.cards

import kotlinx.datetime.Instant
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient

/**
 * A version of a card that is priced and collected separately. Design 0001, section 4.
 *
 * Prices are never serialised with a card (section 5.2), so a card read from a snapshot has prices "never fetched".
 *
 * @property name an open string supplied by Scrydex, such as `reverseHolofoil`; there is no published list
 * @property rawPrices null when never fetched, empty when fetched and there are none
 * @property gradedPrices the same, and always null while [rawPrices] is; may be older than [pricesFetchedAt]
 * (section 6)
 * @property pricesFetchedAt when [rawPrices] came from Scrydex; null exactly when they are
 * @throws IllegalArgumentException if only one of [rawPrices] and [pricesFetchedAt] is null, or if [gradedPrices] is
 * set while [rawPrices] is null
 */
@Serializable
data class CardVariant(
  val name: String,
  val images: List<CardImage>,
  val attributes: VariantAttributes,
  @Transient
  val rawPrices: List<Price.Raw>? = null,
  @Transient
  val gradedPrices: List<Price.Graded>? = null,
  @Transient
  val pricesFetchedAt: Instant? = null,
) {
  init {
    require((rawPrices == null) == (pricesFetchedAt == null)) { "Raw prices and their fetch time are set together" }
    require(gradedPrices == null || rawPrices != null) { "Graded prices are never set without raw prices" }
  }
}

/**
 * Game-specific extras of a variant. One lenient class for every game. Design 0001, section 4 and Appendix A.
 *
 * @property printings One Piece
 * @property borderColor Magic
 */
@Serializable
data class VariantAttributes(
  val printings: List<String> = emptyList(),
  val borderColor: String? = null,
)
