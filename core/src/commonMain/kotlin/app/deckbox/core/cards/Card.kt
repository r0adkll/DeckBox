package app.deckbox.core.cards

import app.deckbox.core.games.Game
import kotlin.jvm.JvmInline
import kotlinx.serialization.Serializable

/**
 * A card from any game: the properties every game shares, plus typed [attributes] for the rest. Design 0001,
 * section 2.1.
 *
 * Serialised because the user database stores "the `Card` without prices" as a snapshot (section 5.2). See
 * [CardVariant.prices].
 */
@Serializable
data class Card(
  val key: CardKey,
  val game: Game,
  /** Lower-case language code, as in [key]. */
  val language: String,
  /** The name as printed, in the card's language. */
  val name: String,
  /** The canonical English name. Equals [name] for English cards; null when no English name is known. */
  val nameEn: String?,
  val number: String,
  val printedNumber: String?,
  val rarity: String?,
  val rarityCode: String?,
  val artist: String?,
  val rules: List<String>,
  val images: List<CardImage>,
  val expansion: ExpansionSummary,
  /** Keyed by format name. The keys are open, and the map is empty when the API gives no legalities. */
  val legalities: Map<String, Legality>,
  val variants: List<CardVariant>,
  val attributes: CardAttributes,
)

/**
 * One image of a card or variant in three sizes. Design 0001, section 2.1; stored as JSON (section 2.2).
 *
 * @property type which side it shows, `front` or `back`
 */
@Serializable
data class CardImage(
  val type: String,
  val small: String,
  val medium: String,
  val large: String,
)

/**
 * A card's status in one format, as delivered. Design 0001, sections 2.1 and 9; stored as JSON (section 2.2).
 *
 * GAP: the design names this type but not its values, and whether Scrydex sends legalities at all is on its
 * verification list (item 1). This carries the upstream string without interpreting it until that is settled.
 */
@Serializable
@JvmInline
value class Legality(val value: String)

/** Which text to show on a card that is not in English. Design 0006, Appendix A; design 0005, Appendix B. */
enum class CardTextMode {
  English,
  Printed,
}
