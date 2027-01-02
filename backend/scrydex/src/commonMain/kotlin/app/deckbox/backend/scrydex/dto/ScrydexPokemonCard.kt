package app.deckbox.backend.scrydex.dto

import kotlinx.serialization.Serializable

/**
 * A Pokémon card as Scrydex sends it. Design 0001, Appendix A says how its fields are read.
 *
 * Only [id] is certain: anything else can be missing on some card. A list that is missing or null is empty.
 *
 * @property number null on some Pocket cards and old promos, and not unique within an old Japanese expansion
 * @property evolvesFrom a list of one where Scrydex sends a text
 * @property nationalPokedexNumbers without those that are not a number
 * @property convertedRetreatCost usually null on a card with free retreat
 * @property language its English name, such as `Japanese`
 * @property languageCode in upper case, such as `JA`
 * @property translation only on a card that is not in English. Without it the texts can be in either language.
 */
@Serializable
data class ScrydexPokemonCard(
  val id: String,
  val name: String? = null,
  val number: String? = null,
  val printedNumber: String? = null,
  val expansionSortOrder: LooseInt = null,
  val rarity: String? = null,
  val rarityCode: String? = null,
  val artist: String? = null,
  val language: String? = null,
  val languageCode: String? = null,
  val supertype: String? = null,
  val subtypes: TextList = emptyList(),
  val types: TextList = emptyList(),
  val hp: String? = null,
  val level: String? = null,
  val evolvesFrom: TextList = emptyList(),
  val rules: TextList = emptyList(),
  val ancientTrait: Ability? = null,
  val abilities: LooseList<Ability> = emptyList(),
  val attacks: LooseList<Attack> = emptyList(),
  val weaknesses: LooseList<TypeEffect> = emptyList(),
  val resistances: LooseList<TypeEffect> = emptyList(),
  val retreatCost: TextList = emptyList(),
  val convertedRetreatCost: String? = null,
  val nationalPokedexNumbers: PokedexNumbers = emptyList(),
  val flavorText: String? = null,
  val regulationMark: String? = null,
  val legalities: LooseList<Legality> = emptyList(),
  val images: LooseList<ScrydexImage> = emptyList(),
  val expansion: Expansion? = null,
  val variants: LooseList<ScrydexVariant> = emptyList(),
  val translation: Translation? = null,
) {
  /** What is read of the card's expansion. See [ScrydexExpansion]. */
  @Serializable
  data class Expansion(
    val id: String? = null,
    val name: String? = null,
    val code: String? = null,
    val isOnlineOnly: Boolean = false,
    val translation: ScrydexExpansion.Translation? = null,
  )

  /** An ability, or an ancient trait, which has no [type]. */
  @Serializable
  data class Ability(
    val type: String? = null,
    val name: String? = null,
    val text: String? = null,
  )

  /** @property damage as printed, such as `90×` or `60+` */
  @Serializable
  data class Attack(
    val cost: TextList = emptyList(),
    val convertedEnergyCost: String? = null,
    val name: String? = null,
    val text: String? = null,
    val damage: String? = null,
  )

  /** A weakness or resistance. */
  @Serializable
  data class TypeEffect(
    val type: String? = null,
    val value: String? = null,
  )

  /**
   * @property format such as `Standard`
   * @property status such as `Legal` or `Not Legal`
   */
  @Serializable
  data class Legality(
    val format: String? = null,
    val status: String? = null,
  )

  @Serializable
  data class Translation(val en: English? = null)

  /** The card's texts and values in English. A list usually, but not always, lines up with the printed one. */
  @Serializable
  data class English(
    val name: String? = null,
    val rarity: String? = null,
    val supertype: String? = null,
    val subtypes: TextList = emptyList(),
    val types: TextList = emptyList(),
    val evolvesFrom: TextList = emptyList(),
    val rules: TextList = emptyList(),
    val ancientTrait: Ability? = null,
    val abilities: LooseList<Ability> = emptyList(),
    val attacks: LooseList<Attack> = emptyList(),
    val weaknesses: LooseList<TypeEffect> = emptyList(),
    val resistances: LooseList<TypeEffect> = emptyList(),
    val retreatCost: TextList = emptyList(),
    val flavorText: String? = null,
  )
}

/** @property type `front` or `back` */
@Serializable
data class ScrydexImage(
  val type: String? = null,
  val small: String? = null,
  val medium: String? = null,
  val large: String? = null,
)
