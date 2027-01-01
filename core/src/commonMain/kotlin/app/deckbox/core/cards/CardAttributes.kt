package app.deckbox.core.cards

import app.deckbox.core.games.Game
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * The part of a card that only its game has. Design 0001, sections 2.1 and 2.3, Appendix A.
 *
 * Stored as JSON with the class discriminator `"game"`, which [StoredJson] sets. Encode and decode it as
 * [CardAttributes], not as a subclass, or the discriminator is left out.
 *
 * A property added to a subclass later must have a default, so that stored rows still decode.
 */
@Serializable
sealed interface CardAttributes {

  /** Whether at least one text has an English translation, so a screen can offer both. Design 0006, section 2. */
  val hasTranslation: Boolean get() = false

  /**
   * Attributes of a Pokémon card. Design 0001, section 3 and Appendix A.
   *
   * [supertype], [subtypes], [types], [evolvesFrom], the types in [weaknesses] and [resistances], [retreatCost] and
   * attack costs are canonical English values, which rules, filters and icons read. An unknown one is null, and in a
   * list it is a null element at its position. The names and texts of [ancientTrait], [abilities] and [attacks], and
   * [flavorText], are as printed.
   *
   * @property native the canonical values as printed; null for English cards
   * @property translation the English texts; null when there are none
   * @property canonicalIncomplete a canonical value, or the card's English name, is unknown, so deck checks report
   * the card as "could not be checked". An unknown rarity or [evolvesFrom] does not set it.
   */
  @Serializable
  @SerialName("pokemon")
  data class Pokemon(
    val supertype: String?,
    val subtypes: List<String?>,
    val types: List<String?>,
    val hp: Stat?,
    val level: String?,
    val evolvesFrom: List<String?>,
    val ancientTrait: Ability?,
    val abilities: List<Ability>,
    val attacks: List<Attack>,
    val weaknesses: List<TypeEffect>,
    val resistances: List<TypeEffect>,
    val retreatCost: List<String?>,
    val convertedRetreatCost: Stat?,
    val nationalPokedexNumbers: List<Int>,
    val flavorText: String?,
    val regulationMark: String?,
    val native: PokemonNativeText? = null,
    val translation: PokemonTranslation? = null,
    val canonicalIncomplete: Boolean = false,
  ) : CardAttributes {
    override val hasTranslation: Boolean get() = translation != null

    /** An ability or ancient trait, as printed. */
    @Serializable
    data class Ability(
      val type: String?,
      val name: String,
      val text: String?,
    )

    /**
     * An attack, as printed except for [cost].
     *
     * @property cost canonical English energy types; a null element is an unknown one
     * @property damage as printed, for example `40+`
     */
    @Serializable
    data class Attack(
      val cost: List<String?>,
      val convertedEnergyCost: Int?,
      val name: String,
      val text: String?,
      val damage: String?,
    )

    /**
     * A weakness or resistance.
     *
     * @property type canonical English energy type; null when it is unknown (section 3)
     * @property value as printed, for example `×2`
     */
    @Serializable
    data class TypeEffect(
      val type: String?,
      val value: String?,
    )
  }

  /**
   * This build cannot read the card's game-specific part: it lacks the game's attributes type, or a stored snapshot
   * does not decode. The rest of the card is whatever could be read. Design 0001, sections 2.1, 2.3 and 5.2
   * (amendment 3, A1).
   *
   * A card rebuilt from such a snapshot has no variants. Deck checks report a card with these attributes as "could
   * not be checked" and still count it towards the deck's size (section 9). It is never written to a snapshot
   * (section 5.2); the repositories see to that, since this type does serialise.
   */
  @Serializable
  @SerialName("unreadable")
  data object Unreadable : CardAttributes
}

/** Whether a card of [game] can have these attributes. [CardAttributes.Unreadable] fits any game. */
fun CardAttributes.belongsTo(game: Game): Boolean = when (this) {
  is CardAttributes.Pokemon -> game == Game.Pokemon
  CardAttributes.Unreadable -> true
}

/**
 * The canonical values of a Pokémon card as printed. Design 0001, section 3 and Appendix A.
 *
 * The mapper gives each list the length and order of its canonical list; this type does not check it. A reader ignores
 * a list of any other length, empty included, and shows the canonical values (amendment 3, E3).
 *
 * @property attackCosts one list per attack
 * @property rarity the canonical value is [Card.rarity]
 */
@Serializable
data class PokemonNativeText(
  val supertype: String? = null,
  val subtypes: List<String> = emptyList(),
  val types: List<String> = emptyList(),
  val weaknessTypes: List<String?> = emptyList(),
  val resistanceTypes: List<String?> = emptyList(),
  val retreatCost: List<String> = emptyList(),
  val attackCosts: List<List<String>> = emptyList(),
  val evolvesFrom: List<String> = emptyList(),
  val rarity: String? = null,
)

/**
 * The English texts of a Pokémon card that is not in English. Design 0001, section 3 and Appendix A.
 *
 * Each list is empty, or has the length and order of the printed list with null where an entry has no translation.
 * The mapper ensures that by dropping a list of another length; this type does not check it.
 *
 * @property rules lines up with [Card.rules]
 */
@Serializable
data class PokemonTranslation(
  val abilities: List<TranslatedText?> = emptyList(),
  val attacks: List<TranslatedText?> = emptyList(),
  val rules: List<String?> = emptyList(),
  val ancientTrait: TranslatedText? = null,
  val flavorText: String? = null,
)

/**
 * The English for one attack, ability or ancient trait. A null property has no translation, so the printed one is
 * shown. Design 0001, section 3 and Appendix A.
 *
 * @property type abilities only
 */
@Serializable
data class TranslatedText(
  val name: String? = null,
  val text: String? = null,
  val type: String? = null,
)

/**
 * A stat, which Scrydex sends as a string because values like `*` occur. Design 0001, section 2.1 and Appendix A.
 *
 * @property raw as delivered
 * @property value the number, or null when [raw] is not one
 */
@Serializable
data class Stat(
  val raw: String,
  val value: Int?,
)
