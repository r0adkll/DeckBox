package app.deckbox.backend.contract

import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

// Every property has a value that is not its default, and no two properties of a type share one, so a property that is
// lost or swapped does not compare equal.

internal val FetchedAt = Instant.parse("2026-12-29T10:15:30Z")
internal val RefreshAt = Instant.parse("2026-12-30T10:15:30Z")

internal val FullTrends = TrendsDto(
  days1 = TrendDto(priceChange = 0.5, percentChange = 0.1),
  days7 = TrendDto(priceChange = -16.59, percentChange = -1.78),
  days14 = TrendDto(priceChange = 14.0, percentChange = 1.4),
  days30 = TrendDto(priceChange = 30.0, percentChange = 3.0),
  days90 = TrendDto(priceChange = 90.0, percentChange = 9.0),
  days180 = TrendDto(priceChange = 180.0, percentChange = 18.0),
)

internal val FullRawPrice = RawPriceDto(
  condition = "NM",
  low = 868.0,
  market = 915.43,
  currency = "USD",
  isPerfect = true,
  isSigned = true,
  isError = true,
  trends = FullTrends,
)

internal val FullGradedPrice = GradedPriceDto(
  company = "PSA",
  grade = "9.5",
  low = 2350.0,
  mid = 2566.0,
  high = 2650.0,
  market = 2567.88,
  currency = "USD",
  isPerfect = true,
  isSigned = true,
  isError = true,
  trends = FullTrends,
)

internal val FrontImage = ImageDto(type = "front", small = "https://s", medium = "https://m", large = "https://l")

internal val FullVariant = VariantDto(
  name = "holofoil",
  images = listOf(FrontImage),
  attributes = VariantAttributesDto(printings = listOf("PRB01"), borderColor = "black"),
  rawPrices = listOf(FullRawPrice),
  gradedPrices = listOf(FullGradedPrice),
  pricesFetchedAt = FetchedAt,
  nextPriceRefreshNotBefore = RefreshAt,
)

/** A Japanese card's attributes, with unknown canonical values and a partial translation. */
internal val FullPokemon = CardAttributesDto.Pokemon(
  supertype = "Pokémon",
  subtypes = listOf("Stage 2", null),
  types = listOf(null, "Fire"),
  hp = StatDto(raw = "330", value = 330),
  level = "76",
  evolvesFrom = listOf("Charmeleon", null),
  ancientTrait = CardAttributesDto.Pokemon.Ability(type = null, name = "古代能力", text = "古代"),
  abilities = listOf(CardAttributesDto.Pokemon.Ability(type = "特性", name = "れんごくしはい", text = "山札から")),
  attacks = listOf(
    CardAttributesDto.Pokemon.Attack(
      cost = listOf("Fire", null),
      convertedEnergyCost = 2,
      name = "バーニングダーク",
      text = "追加",
      damage = "180+",
    ),
  ),
  weaknesses = listOf(CardAttributesDto.Pokemon.TypeEffect(type = "Grass", value = "×2")),
  resistances = listOf(CardAttributesDto.Pokemon.TypeEffect(type = null, value = "-30")),
  retreatCost = listOf("Colorless", null),
  convertedRetreatCost = StatDto(raw = "*", value = null),
  nationalPokedexNumbers = listOf(6),
  flavorText = "ほのお",
  regulationMark = "G",
  native = PokemonNativeTextDto(
    supertype = "ポケモン",
    subtypes = listOf("2進化", "未知"),
    types = listOf("悪", "炎"),
    weaknessTypes = listOf("草"),
    resistanceTypes = listOf(null),
    retreatCost = listOf("無", "謎"),
    attackCosts = listOf(listOf("炎", "謎")),
    evolvesFrom = listOf("リザード", "未知"),
    rarity = "RR",
  ),
  translation = PokemonTranslationDto(
    abilities = listOf(TranslatedTextDto(name = "Infernal Reign", text = "Search", type = "Ability")),
    attacks = listOf(null),
    rules = listOf(null, "ex rule"),
    ancientTrait = TranslatedTextDto(name = "Trait"),
    flavorText = "It spits fire",
  ),
)

internal val FullCard = CardDto(
  id = "sv3_ja-66",
  game = "pokemon",
  language = "ja",
  name = "リザードンex",
  nameEn = "Charizard ex",
  number = "66",
  printedNumber = "066/108",
  sortOrder = 67,
  rarity = "Double Rare",
  rarityCode = "RR",
  artist = "5ban Graphics",
  rules = listOf("ルール1", "ルール2"),
  images = listOf(FrontImage, FrontImage.copy(type = "back")),
  expansion = ExpansionRefDto(id = "sv3_ja", name = "黒炎の支配者", nameEn = "Ruler of the Black Flame", code = "SV3"),
  legalities = mapOf("standard" to "banned"),
  variants = listOf(FullVariant),
  attributes = FullPokemon,
  canonicalIncomplete = true,
  updatedAt = FetchedAt,
)

/** A card with nothing that may be left out. */
internal val MinimalCard = CardDto(
  id = "base1-96",
  game = "pokemon",
  language = "en",
  name = "Double Colorless Energy",
  nameEn = null,
  number = "96",
  printedNumber = null,
  sortOrder = null,
  rarity = null,
  rarityCode = null,
  artist = null,
  rules = emptyList(),
  images = emptyList(),
  expansion = ExpansionRefDto(id = "base1", name = "Base"),
  variants = emptyList(),
  attributes = CardAttributesDto.Pokemon(
    supertype = null,
    subtypes = emptyList(),
    types = emptyList(),
    hp = null,
    level = null,
    evolvesFrom = emptyList(),
    ancientTrait = null,
    abilities = emptyList(),
    attacks = emptyList(),
    weaknesses = emptyList(),
    resistances = emptyList(),
    retreatCost = emptyList(),
    convertedRetreatCost = null,
    nationalPokedexNumbers = emptyList(),
    flavorText = null,
    regulationMark = null,
  ),
  updatedAt = FetchedAt,
)

internal val FullExpansion = ExpansionDto(
  id = "sv3_ja",
  game = "pokemon",
  language = "ja",
  name = "黒炎の支配者",
  nameEn = "Ruler of the Black Flame",
  code = "SV3",
  series = "Scarlet & Violet",
  type = "core",
  total = 141,
  printedTotal = 108,
  releaseDate = LocalDate(2023, 7, 28),
  logo = "https://logo",
  symbol = "https://symbol",
  isOnlineOnly = true,
  attributes = JsonObject(mapOf("block" to JsonPrimitive("SV"))),
  updatedAt = FetchedAt,
)
