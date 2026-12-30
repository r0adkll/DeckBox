package app.deckbox.core.cards

import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient

/**
 * A version of a card that is priced and collected separately. Design 0001, section 4.
 *
 * GAP: the time the prices were fetched (section 6, `pricesFetchedAt`) is not in the design's sketch of this type,
 * so neither that time nor the difference between "no prices" and "prices never fetched" can be read from it.
 *
 * @property name an open string supplied by Scrydex, such as `reverseHolofoil`; there is no published list
 * @property prices never serialised: a card snapshot is the card without prices (section 5.2), and the catalog
 * stores prices in columns of their own (section 6)
 */
@Serializable
data class CardVariant(
  val name: String,
  val images: List<CardImage>,
  @Transient
  val prices: List<Price> = emptyList(),
  val attributes: VariantAttributes,
)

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
