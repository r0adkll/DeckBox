package app.deckbox.core.cards

import app.deckbox.core.games.Game

/** A Japanese card with every property set, so a round trip that drops one is noticed. */
internal val JapaneseAttributes = CardAttributes.Pokemon(
  supertype = "Pokémon",
  subtypes = listOf("Stage 2", "ex"),
  types = listOf("Fire", "Dragon"),
  hp = Stat(raw = "330", value = 330),
  level = "76",
  evolvesFrom = listOf("Charmeleon"),
  ancientTrait = CardAttributes.Pokemon.Ability(type = null, name = "Ω連打", text = "text"),
  abilities = listOf(CardAttributes.Pokemon.Ability(type = "特性", name = "れんごくしはい", text = "a, \"b\"")),
  attacks = listOf(
    CardAttributes.Pokemon.Attack(
      cost = listOf("Fire", "Fire"),
      convertedEnergyCost = 2,
      name = "バーニングダーク",
      text = "text",
      damage = "180+",
    ),
  ),
  weaknesses = listOf(CardAttributes.Pokemon.TypeEffect(type = "Grass", value = "×2")),
  resistances = listOf(CardAttributes.Pokemon.TypeEffect(type = null, value = "-30")),
  retreatCost = listOf("Colorless", "Colorless"),
  convertedRetreatCost = Stat(raw = "2", value = 2),
  nationalPokedexNumbers = listOf(6),
  flavorText = "flavor",
  regulationMark = "G",
  native = PokemonNativeText(supertype = "ポケモン", subtypes = listOf("2進化"), types = listOf("炎")),
  canonicalIncomplete = true,
)

internal val JapaneseCard = Card(
  key = CardKey("pokemon:ja:sv3_ja-66"),
  game = Game.Pokemon,
  language = "ja",
  name = "リザードンex",
  nameEn = "Charizard ex",
  number = "66",
  printedNumber = "066/108",
  rarity = "Double Rare",
  rarityCode = "RR",
  artist = "5ban Graphics",
  rules = listOf("one, two", "three"),
  images = listOf(CardImage(type = "front", small = "s", medium = "m", large = "l")),
  expansion = ExpansionSummary(
    key = ExpansionKey("pokemon:ja:sv3_ja"),
    name = "黒炎の支配者",
    nameEn = "Ruler of the Black Flame",
    code = "SV3",
  ),
  legalities = mapOf("standard" to Legality("banned")),
  variants = listOf(
    CardVariant(
      name = "holofoil",
      images = listOf(CardImage(type = "back", small = "vs", medium = "vm", large = "vl")),
      attributes = VariantAttributes(printings = listOf("p1"), borderColor = "black"),
    ),
  ),
  attributes = JapaneseAttributes,
)
