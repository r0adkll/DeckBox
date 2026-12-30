package app.deckbox.backend.contract.search

/** The ids of the fields in [PokemonSearchSchema]. */
object PokemonFieldIds {
  const val TYPES = "types"
  const val SUPERTYPE = "supertype"
  const val SUBTYPES = "subtypes"
  const val RARITY = "rarity"

  /** Its values are expansion ids. */
  const val EXPANSION = "expansion"
  const val HP = "hp"

  /** The number of energies it costs to retreat. */
  const val RETREAT_COST = "retreatCost"

  /** The number of energies of any one attack. */
  const val ATTACK_COST = "attackCost"

  /** The damage of any one attack. */
  const val ATTACK_DAMAGE = "attackDamage"
  const val WEAKNESSES = "weaknesses"
  const val RESISTANCES = "resistances"
  const val EVOLVES_FROM = "evolvesFrom"
}

private val EnergyTypes = listOf(
  "Colorless",
  "Darkness",
  "Dragon",
  "Fairy",
  "Fighting",
  "Fire",
  "Grass",
  "Lightning",
  "Metal",
  "Psychic",
  "Water",
)

private val Supertypes = listOf("Energy", "Pokémon", "Trainer")

// GAP: Scrydex publishes no list of subtypes or rarities. These are pokemontcg.io's, copied unchanged on 2026-12-30,
// oddities included, and wait for a check against real Scrydex responses.
private val Subtypes = listOf(
  "ACE SPEC",
  "Ancient",
  "BREAK",
  "Baby",
  "Basic",
  "EX",
  "Eternamax",
  "Fusion Strike",
  "Future",
  "GX",
  "Goldenrod Game Corner",
  "Item",
  "LEGEND",
  "LEVEL-UP",
  "Level-Up",
  "MEGA",
  "Pokémon Tool",
  "Pokémon Tool F",
  "Prime",
  "Prism Star",
  "Radiant",
  "Rapid Strike",
  "Restored",
  "Rocket's Secret Machine",
  "SP",
  "Single Strike",
  "Special",
  "Stadium",
  "Stage 1",
  "Stage 2",
  "Star",
  "Supporter",
  "TAG TEAM",
  "Team Plasma",
  "Technical Machine",
  "Tera",
  "Ultra Beast",
  "V",
  "V-UNION",
  "VMAX",
  "VSTAR",
  "ex",
)

private val Rarities = listOf(
  "ACE SPEC Rare",
  "Amazing Rare",
  "Black White Rare",
  "Classic Collection",
  "Common",
  "Double Rare",
  "Futuristic Rare",
  "Holo Rare V",
  "Holo Rare VMAX",
  "Holo Rare VSTAR",
  "Hyper Rare",
  "Illustration Rare",
  "LEGEND",
  "MEGA_ATTACK_RARE",
  "Mega Hyper Rare",
  "Pikachu Rare",
  "Promo",
  "Radiant Rare",
  "Rare",
  "Rare ACE",
  "Rare BREAK",
  "Rare Holo",
  "Rare Holo EX",
  "Rare Holo GX",
  "Rare Holo LV.X",
  "Rare Holo Star",
  "Rare Holo V",
  "Rare Holo VMAX",
  "Rare Holo VSTAR",
  "Rare Holo ex",
  "Rare Prime",
  "Rare Prism Star",
  "Rare Rainbow",
  "Rare Secret",
  "Rare Shining",
  "Rare Shiny",
  "Rare Shiny GX",
  "Rare Ultra",
  "Shiny Rare",
  "Shiny Ultra Rare",
  "Special Illustration Rare",
  "Trainer Gallery Rare Holo",
  "Ultra Rare",
  "Uncommon",
)

private val ChoiceOperators = setOf(Operator.AnyOf, Operator.Equals, Operator.Not)
private val RangeOperators = setOf(Operator.Range, Operator.Not)
private val TextOperators = setOf(Operator.Equals, Operator.Contains, Operator.Not)

private fun rangeField(id: String, max: Double) =
  SearchField(id, FieldKind.Range, RangeOperators, numeric = true, min = 0.0, max = max)

/** What can be searched in Pokémon. Design 0001, section 7 and design 0002, "Search". */
val PokemonSearchSchema: SearchSchema = SearchSchema(
  game = "pokemon",
  fields = listOf(
    SearchField(PokemonFieldIds.TYPES, FieldKind.MultiChoice, ChoiceOperators, options = EnergyTypes),
    SearchField(PokemonFieldIds.SUPERTYPE, FieldKind.Choice, ChoiceOperators, options = Supertypes),
    SearchField(PokemonFieldIds.SUBTYPES, FieldKind.MultiChoice, ChoiceOperators, options = Subtypes),
    SearchField(PokemonFieldIds.RARITY, FieldKind.Choice, ChoiceOperators, options = Rarities),
    SearchField(PokemonFieldIds.EXPANSION, FieldKind.Choice, ChoiceOperators),
    rangeField(PokemonFieldIds.HP, max = 400.0),
    rangeField(PokemonFieldIds.RETREAT_COST, max = 4.0),
    rangeField(PokemonFieldIds.ATTACK_COST, max = 6.0),
    rangeField(PokemonFieldIds.ATTACK_DAMAGE, max = 300.0),
    SearchField(PokemonFieldIds.WEAKNESSES, FieldKind.MultiChoice, ChoiceOperators, options = EnergyTypes),
    SearchField(PokemonFieldIds.RESISTANCES, FieldKind.MultiChoice, ChoiceOperators, options = EnergyTypes),
    SearchField(PokemonFieldIds.EVOLVES_FROM, FieldKind.Text, TextOperators),
  ),
)
