package app.deckbox.core.cards

import app.deckbox.core.games.Game
import kotlin.jvm.JvmInline
import kotlinx.serialization.Serializable

/**
 * Identifies a card by game, language and Scrydex id: `pokemon:en:base1-4`. Design 0001, section 1.
 *
 * [of] is the one builder and [parse] the one parser. The constructor accepts only the canonical form that [of]
 * produces, so two keys for the same card are always equal.
 *
 * @throws IllegalArgumentException if [value] is not a well-formed key
 */
@Serializable
@JvmInline
value class CardKey(val value: String) {
  init {
    requireNotNull(KeyParts.parse(value)) { "Malformed card key: '$value'" }
  }

  val game: Game get() = parts.game

  /** Lower-case language code, such as `en` or `ja`. */
  val language: String get() = parts.language

  /** The Scrydex id, unchanged. */
  val id: String get() = parts.id

  private val parts: KeyParts get() = checkNotNull(KeyParts.parse(value))

  companion object {
    /**
     * Builds a key. [languageCode] is lower-cased, and a card without one is treated as `en`.
     *
     * @throws IllegalArgumentException if [languageCode] or [id] cannot form a well-formed key
     */
    fun of(game: Game, languageCode: String?, id: String): CardKey =
      CardKey(KeyParts.format(game, languageCode, id))

    /** The key written as [value], or null when it is malformed. */
    fun parse(value: String): CardKey? = if (KeyParts.parse(value) != null) CardKey(value) else null
  }
}

/**
 * Identifies an expansion by game, language and Scrydex id: `pokemon:ja:sv10_ja`. Design 0001, section 1.
 *
 * Follows the same rules as [CardKey].
 *
 * @throws IllegalArgumentException if [value] is not a well-formed key
 */
@Serializable
@JvmInline
value class ExpansionKey(val value: String) {
  init {
    requireNotNull(KeyParts.parse(value)) { "Malformed expansion key: '$value'" }
  }

  val game: Game get() = parts.game

  /** Lower-case language code, such as `en` or `ja`. */
  val language: String get() = parts.language

  /** The Scrydex id, unchanged. */
  val id: String get() = parts.id

  private val parts: KeyParts get() = checkNotNull(KeyParts.parse(value))

  companion object {
    /**
     * Builds a key. [languageCode] is lower-cased, and an expansion without one is treated as `en`.
     *
     * @throws IllegalArgumentException if [languageCode] or [id] cannot form a well-formed key
     */
    fun of(game: Game, languageCode: String?, id: String): ExpansionKey =
      ExpansionKey(KeyParts.format(game, languageCode, id))

    /** The key written as [value], or null when it is malformed. */
    fun parse(value: String): ExpansionKey? = if (KeyParts.parse(value) != null) ExpansionKey(value) else null
  }
}

/** The `game:language:id` format shared by both keys. Only the id may contain the separator. */
private class KeyParts(val game: Game, val language: String, val id: String) {
  companion object {
    private const val SEPARATOR = ':'
    private const val DEFAULT_LANGUAGE = "en"

    fun format(game: Game, languageCode: String?, id: String): String {
      val language = (languageCode ?: DEFAULT_LANGUAGE).lowercase()
      // Checked here because the parser would read "ja:x" as language "ja" and move the rest into the id.
      require(SEPARATOR !in language) { "Language code must not contain '$SEPARATOR': '$languageCode'" }
      return "${game.slug}$SEPARATOR$language$SEPARATOR$id"
    }

    fun parse(value: String): KeyParts? {
      val segments = value.split(SEPARATOR, limit = 3)
      if (segments.size != 3) return null
      val (slug, language, id) = segments
      val game = Game.fromSlug(slug) ?: return null
      if (language.isBlank() || language != language.lowercase() || id.isBlank()) return null
      return KeyParts(game, language, id)
    }
  }
}
