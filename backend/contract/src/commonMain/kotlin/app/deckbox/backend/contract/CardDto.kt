package app.deckbox.backend.contract

import kotlinx.datetime.Instant
import kotlinx.serialization.Serializable

/**
 * A card from any game. Design 0002, "Wire types" and Appendix F.
 *
 * @property id Scrydex's id, unique only within [game] and [language]
 * @property game the game's slug, as in the routes
 * @property language lower-case language code, such as `en` or `ja`
 * @property name as printed, in the card's language
 * @property nameEn the canonical English name; null when none is known, which sets [canonicalIncomplete]
 * @property rarity canonical English; null when unknown, which does not set [canonicalIncomplete]
 * @property legalities by format name; empty when Scrydex gives none
 * @property canonicalIncomplete a canonical value that deck checks read is unknown, here or in [attributes]
 */
@Serializable
data class CardDto(
  val id: String,
  val game: String,
  val language: String,
  val name: String,
  val nameEn: String?,
  val number: String,
  val printedNumber: String?,
  val sortOrder: Int?,
  val rarity: String?,
  val rarityCode: String?,
  val artist: String?,
  val rules: List<String>,
  val images: List<ImageDto>,
  val expansion: ExpansionRefDto,
  val legalities: Map<String, String> = emptyMap(),
  val variants: List<VariantDto>,
  val attributes: CardAttributesDto,
  val canonicalIncomplete: Boolean = false,
  val updatedAt: Instant,
)

/**
 * One image of a card or variant in three sizes, as URLs. Design 0002, Appendix F.
 *
 * @property type which side it shows, `front` or `back`
 */
@Serializable
data class ImageDto(
  val type: String,
  val small: String,
  val medium: String,
  val large: String,
)

/**
 * A version of a card that is priced separately. Design 0002, "Wire types", "Prices on the wire" and Appendix F.
 *
 * An absent price list never overwrites a stored one.
 *
 * @property name an open string supplied by Scrydex, such as `reverseHolofoil`
 * @property rawPrices null when not included in this response, empty when fetched and there are none
 * @property gradedPrices the same rule as [rawPrices]
 * @property pricesFetchedAt when the prices came from Scrydex; present exactly when [rawPrices] is
 * @property nextPriceRefreshNotBefore the earliest time the server could have newer prices; sent with [pricesFetchedAt]
 */
@Serializable
data class VariantDto(
  val name: String,
  val images: List<ImageDto> = emptyList(),
  val attributes: VariantAttributesDto = VariantAttributesDto(),
  val rawPrices: List<RawPriceDto>? = null,
  val gradedPrices: List<GradedPriceDto>? = null,
  val pricesFetchedAt: Instant? = null,
  val nextPriceRefreshNotBefore: Instant? = null,
)

/**
 * Game-specific extras of a variant, in one class for every game. Design 0002, "Wire types" and design 0001, Appendix A.
 *
 * @property printings One Piece
 * @property borderColor Magic
 */
@Serializable
data class VariantAttributesDto(
  val printings: List<String> = emptyList(),
  val borderColor: String? = null,
)
