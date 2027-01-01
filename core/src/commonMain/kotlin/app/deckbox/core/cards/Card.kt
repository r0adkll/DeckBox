package app.deckbox.core.cards

import app.deckbox.core.games.Game
import app.deckbox.core.settings.EnumSetting
import app.deckbox.core.settings.EnumSettingProvider
import kotlin.jvm.JvmInline
import kotlinx.serialization.Serializable

/**
 * A card from any game: the properties every game shares, plus typed [attributes] for the rest. Design 0001,
 * section 2.1.
 *
 * Serialised because the user database stores a card as a JSON snapshot (section 5.2). A snapshot has no prices; see
 * [CardVariant].
 */
@Serializable
data class Card(
  val key: CardKey,
  /** The name as printed, in the card's language. */
  val name: String,
  /** The canonical English name. Equals [name] for English cards; null when no English name is known. */
  val nameEn: String?,
  val number: String,
  val printedNumber: String?,
  val sortOrder: Int?,
  /** Canonical English. Null when unknown, which does not mark a card incomplete. */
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
) {
  val game: Game get() = key.game

  /** Lower-case language code, such as `en` or `ja`. */
  val language: String get() = key.language

  /** The front of the card, or the first image if none is marked as the front. Null for a card without images. */
  val frontImage: CardImage? get() = images.firstOrNull { it.type == CardImage.FRONT } ?: images.firstOrNull()
}

/**
 * One image of a card or variant in three sizes. Design 0001, section 2.1; stored as JSON (section 2.2).
 *
 * @property type which side it shows, [FRONT] or `back`
 */
@Serializable
data class CardImage(
  val type: String,
  val small: String,
  val medium: String,
  val large: String,
) {
  companion object {
    const val FRONT = "front"
  }
}

/**
 * A card's status in one format, as delivered. Design 0001, sections 2.1 and 9; stored as JSON (section 2.2).
 *
 * Only a game's rules interpret [value], and one they do not know is never treated as legal.
 *
 * GAP: which values occur, and whether Scrydex sends legalities at all, waits for a live key (design 0001, "To
 * verify", item 1).
 */
@Serializable
@JvmInline
value class Legality(val value: String)

/** Which text to show on a card that is not in English. Design 0006, Appendix A; design 0005, Appendix B. */
enum class CardTextMode(override val storageKey: String) : EnumSetting {
  /** English where the card has a translation. */
  English("english"),
  Printed("printed"),
  ;

  companion object : EnumSettingProvider<CardTextMode> {
    override fun fromStorageKey(key: String?): CardTextMode = entries.find { it.storageKey == key } ?: English
  }
}
