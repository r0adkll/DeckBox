package app.deckbox.games.pokemon.impl

/** Every label key of Pokémon's definition. The `ui` module has a string for each one in [all]. Design 0006, section 3. */
object PokemonLabels {
  const val FORMAT_STANDARD = "format_standard"
  const val FORMAT_EXPANDED = "format_expanded"
  const val FORMAT_UNLIMITED = "format_unlimited"

  const val FILTER_GROUP_CARD = "filter_group_card"
  const val FILTER_GROUP_PRINT = "filter_group_print"
  const val FILTER_GROUP_BATTLE = "filter_group_battle"

  const val FILTER_SUPERTYPE = "filter_supertype"
  const val FILTER_TYPES = "filter_types"
  const val FILTER_SUBTYPES = "filter_subtypes"
  const val FILTER_HP = "filter_hp"
  const val FILTER_EVOLVES_FROM = "filter_evolves_from"
  const val FILTER_EXPANSION = "filter_expansion"
  const val FILTER_RARITY = "filter_rarity"
  const val FILTER_ATTACK_COST = "filter_attack_cost"
  const val FILTER_ATTACK_DAMAGE = "filter_attack_damage"
  const val FILTER_WEAKNESSES = "filter_weaknesses"
  const val FILTER_RESISTANCES = "filter_resistances"
  const val FILTER_RETREAT_COST = "filter_retreat_cost"

  const val SECTION_POKEMON = "section_pokemon"
  const val SECTION_TRAINER = "section_trainer"
  const val SECTION_ENERGY = "section_energy"
  const val SECTION_OTHER = "section_other"

  const val TIP_POKEMON = "tip_pokemon"
  const val TIP_TRAINER = "tip_trainer"
  const val TIP_ENERGY = "tip_energy"

  /** Basic Energy to add. Arguments: how many, and the canonical type, such as `Fire`. */
  const val SUGGESTION_BASIC_ENERGY = "suggestion_basic_energy"

  const val COUNTER_POKEMON = "counter_pokemon"
  const val COUNTER_TRAINER = "counter_trainer"
  const val COUNTER_ENERGY = "counter_energy"
  const val COUNTER_OTHER = "counter_other"

  const val PICKER_POKEMON = "picker_pokemon"
  const val PICKER_TRAINER = "picker_trainer"
  const val PICKER_ENERGY = "picker_energy"
  const val PICKER_BASIC_ENERGY = "picker_basic_energy"

  /** Cards that evolve from one card. Argument: that card's canonical name. */
  const val PICKER_EVOLVES_FROM = "picker_evolves_from"

  const val RELATED_SIMILAR = "related_similar"
  const val RELATED_EVOLVES_FROM = "related_evolves_from"

  /** A series. Argument: its name as the catalog gives it. */
  const val EXPANSION_SERIES = "expansion_series"

  /** Expansions with no series. */
  const val EXPANSION_OTHER = "expansion_other"

  val all: Set<String> = setOf(
    FORMAT_STANDARD,
    FORMAT_EXPANDED,
    FORMAT_UNLIMITED,
    FILTER_GROUP_CARD,
    FILTER_GROUP_PRINT,
    FILTER_GROUP_BATTLE,
    FILTER_SUPERTYPE,
    FILTER_TYPES,
    FILTER_SUBTYPES,
    FILTER_HP,
    FILTER_EVOLVES_FROM,
    FILTER_EXPANSION,
    FILTER_RARITY,
    FILTER_ATTACK_COST,
    FILTER_ATTACK_DAMAGE,
    FILTER_WEAKNESSES,
    FILTER_RESISTANCES,
    FILTER_RETREAT_COST,
    SECTION_POKEMON,
    SECTION_TRAINER,
    SECTION_ENERGY,
    SECTION_OTHER,
    TIP_POKEMON,
    TIP_TRAINER,
    TIP_ENERGY,
    SUGGESTION_BASIC_ENERGY,
    COUNTER_POKEMON,
    COUNTER_TRAINER,
    COUNTER_ENERGY,
    COUNTER_OTHER,
    PICKER_POKEMON,
    PICKER_TRAINER,
    PICKER_ENERGY,
    PICKER_BASIC_ENERGY,
    PICKER_EVOLVES_FROM,
    RELATED_SIMILAR,
    RELATED_EVOLVES_FROM,
    EXPANSION_SERIES,
    EXPANSION_OTHER,
  )

  /** How many arguments a key takes. One that is not here takes none. */
  val arguments: Map<String, Int> = mapOf(
    SUGGESTION_BASIC_ENERGY to 2,
    PICKER_EVOLVES_FROM to 1,
    EXPANSION_SERIES to 1,
  )

  /** The keys of tips, which have a title, advice and a button instead of one text. */
  val tips: Set<String> = setOf(TIP_POKEMON, TIP_TRAINER, TIP_ENERGY)
}
