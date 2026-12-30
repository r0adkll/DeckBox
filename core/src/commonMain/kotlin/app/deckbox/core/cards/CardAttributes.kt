package app.deckbox.core.cards

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * The part of a card that only its game has. Design 0001, sections 2.1 and 2.3, Appendix A.
 *
 * Stored as JSON with the class discriminator `"game"`, which [StoredJson] sets. Encode and decode it as
 * [CardAttributes], not as a subclass, or the discriminator is left out.
 *
 * A property added to a subclass later must be nullable or have a default, so that stored rows still decode.
 */
@Serializable
sealed interface CardAttributes {

  /**
   * Attributes of a Pokémon card. Design 0001, section 3 and Appendix A.
   *
   * [supertype], [subtypes], [types], the types in [weaknesses] and [resistances], [retreatCost] and attack costs
   * are canonical English values, which rules, filters and icons read. The names and texts of [abilities] and
   * [attacks], and [flavorText], are as printed.
   *
   * GAP: Appendix A also has `translation: PokemonTranslation?`, the English attack, ability and rules text. The
   * design does not say how a partial translation lines up with the printed attacks and abilities, so the property
   * is left out. It is nullable with a default, so it can be added without breaking stored rows.
   *
   * @property native the printed values behind the canonical ones; null for English cards
   * @property canonicalIncomplete a canonical value, or the card's English name, is unknown, so deck checks report
   * the card as "could not be checked"
   */
  @Serializable
  @SerialName("pokemon")
  data class Pokemon(
    val supertype: String?,
    val subtypes: List<String>,
    val types: List<String>,
    val hp: Stat?,
    val level: String?,
    val evolvesFrom: List<String>,
    val ancientTrait: Ability?,
    val abilities: List<Ability>,
    val attacks: List<Attack>,
    val weaknesses: List<TypeEffect>,
    val resistances: List<TypeEffect>,
    val retreatCost: List<String>,
    val convertedRetreatCost: Stat?,
    val nationalPokedexNumbers: List<Int>,
    val flavorText: String?,
    val regulationMark: String?,
    val native: PokemonNativeText? = null,
    val canonicalIncomplete: Boolean = false,
  ) : CardAttributes {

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
     * @property cost canonical English energy types
     * @property damage as printed, for example `40+`
     */
    @Serializable
    data class Attack(
      val cost: List<String>,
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
}

/** The canonicalised values of a Pokémon card as printed. Design 0001, section 3 and Appendix A. */
@Serializable
data class PokemonNativeText(
  val supertype: String?,
  val subtypes: List<String>,
  val types: List<String>,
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
