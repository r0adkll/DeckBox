package app.deckbox.core.games

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * A trading card game, identified by its Scrydex slug. Design 0001, section 1.
 *
 * The serial name of each entry is its slug, so stored JSON, keys and the discriminator of a card's attributes all
 * spell a game the same way.
 */
@Serializable
enum class Game(val slug: String) {
  @SerialName("pokemon")
  Pokemon("pokemon"),

  @SerialName("lorcana")
  Lorcana("lorcana"),

  @SerialName("magicthegathering")
  Magic("magicthegathering"),

  @SerialName("gundam")
  Gundam("gundam"),

  @SerialName("onepiece")
  OnePiece("onepiece"),

  @SerialName("riftbound")
  Riftbound("riftbound"),
  ;

  companion object {
    /** The game with exactly this [slug], or null when there is none. */
    fun fromSlug(slug: String): Game? = entries.find { it.slug == slug }
  }
}
