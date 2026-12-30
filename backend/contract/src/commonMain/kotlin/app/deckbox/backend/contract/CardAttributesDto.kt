package app.deckbox.backend.contract

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonClassDiscriminator

/**
 * The part of a card that only its game has. Design 0002, "Wire types" and Appendix F; the properties are those of
 * design 0001, Appendix A.
 *
 * The discriminator `"game"` names the class. Encode and decode it as [CardAttributesDto], not as a subclass, or the
 * discriminator is left out.
 */
@OptIn(ExperimentalSerializationApi::class)
@Serializable
@JsonClassDiscriminator("game")
sealed interface CardAttributesDto {

  /**
   * Attributes of a Pokémon card. Design 0001, section 3 and Appendix A.
   *
   * [supertype], [subtypes], [types], [evolvesFrom], the types in [weaknesses] and [resistances], [retreatCost] and
   * attack costs are canonical English values. An unknown one is null, and in a list it is a null element at its
   * position. The names and texts of [ancientTrait], [abilities] and [attacks], and [flavorText], are as printed.
   *
   * Whether a canonical value is missing is on the card: [CardDto.canonicalIncomplete].
   *
   * @property native the canonical values as printed; null for English cards
   * @property translation the English texts; null when there are none
   */
  @Serializable
  @SerialName("pokemon")
  data class Pokemon(
    val supertype: String?,
    val subtypes: List<String?>,
    val types: List<String?>,
    val hp: StatDto?,
    val level: String?,
    val evolvesFrom: List<String?>,
    val ancientTrait: Ability?,
    val abilities: List<Ability>,
    val attacks: List<Attack>,
    val weaknesses: List<TypeEffect>,
    val resistances: List<TypeEffect>,
    val retreatCost: List<String?>,
    val convertedRetreatCost: StatDto?,
    val nationalPokedexNumbers: List<Int>,
    val flavorText: String?,
    val regulationMark: String?,
    val native: PokemonNativeTextDto? = null,
    val translation: PokemonTranslationDto? = null,
  ) : CardAttributesDto {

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
     * @property type canonical English energy type; null when unknown
     * @property value as printed, for example `×2`
     */
    @Serializable
    data class TypeEffect(
      val type: String?,
      val value: String?,
    )
  }

  /**
   * Attributes of a game this build does not know, so that an old app survives a new game. [ContractJson] decodes to
   * it; the server never sends it.
   */
  @Serializable
  @SerialName("unknown")
  data object Unknown : CardAttributesDto
}

/**
 * The canonical values of a Pokémon card as printed. Design 0001, section 3 and Appendix A.
 *
 * The mapper gives each list the length and order of its canonical list; this type does not check it. A reader ignores
 * a list of any other length, empty included.
 *
 * @property attackCosts one list per attack
 * @property rarity the canonical value is [CardDto.rarity]
 */
@Serializable
data class PokemonNativeTextDto(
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
 *
 * @property rules lines up with [CardDto.rules]
 */
@Serializable
data class PokemonTranslationDto(
  val abilities: List<TranslatedTextDto?> = emptyList(),
  val attacks: List<TranslatedTextDto?> = emptyList(),
  val rules: List<String?> = emptyList(),
  val ancientTrait: TranslatedTextDto? = null,
  val flavorText: String? = null,
)

/**
 * The English for one attack, ability or ancient trait. A null property has no translation. Design 0001, Appendix A.
 *
 * @property type abilities only
 */
@Serializable
data class TranslatedTextDto(
  val name: String? = null,
  val text: String? = null,
  val type: String? = null,
)

/**
 * A stat, which Scrydex sends as a string because values like `*` occur. Design 0002, Appendix F.
 *
 * @property raw as delivered
 * @property value the number, or null when [raw] is not one
 */
@Serializable
data class StatDto(
  val raw: String,
  val value: Int?,
)
