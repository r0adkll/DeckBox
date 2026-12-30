package app.deckbox.network.test

import app.deckbox.backend.contract.CardBatchDto
import app.deckbox.backend.contract.CardDto
import app.deckbox.backend.contract.ConfigDto
import app.deckbox.backend.contract.ContractJson
import app.deckbox.backend.contract.ExpansionDto
import app.deckbox.backend.contract.PageDto
import app.deckbox.backend.contract.PricesDto
import kotlinx.serialization.KSerializer
import kotlinx.serialization.builtins.ListSerializer

/** A response body as [json], and the [value] it decodes to. */
class CatalogFixture<T>(val json: String, val serializer: KSerializer<T>) {
  val value: T by lazy { ContractJson.decodeFromString(serializer, json) }
}

/**
 * Hand-written response bodies in wire-type form, design 0002, Appendix F. The values are representative, not recorded:
 * Scrydex's ids, Japanese numbers and variant names have not been checked against its API.
 */
object CatalogFixtures {

  private const val BASE = """
    {
      "id": "base1", "game": "pokemon", "language": "en", "name": "Base", "nameEn": "Base", "code": "BS",
      "series": "Base", "type": "core", "total": 102, "printedTotal": 102, "releaseDate": "1999-01-09",
      "logo": "https://logo", "symbol": "https://symbol", "updatedAt": "2026-12-29T10:15:30Z"
    }
  """

  private const val OBSIDIAN_FLAMES = """
    {
      "id": "sv3", "game": "pokemon", "language": "en", "name": "Obsidian Flames", "nameEn": "Obsidian Flames",
      "code": "OBF", "series": "Scarlet & Violet", "type": "core", "total": 230, "printedTotal": 197,
      "releaseDate": "2023-08-11", "updatedAt": "2026-12-29T10:15:30Z"
    }
  """

  private const val RULER_OF_THE_BLACK_FLAME = """
    {
      "id": "sv3_ja", "game": "pokemon", "language": "ja", "name": "黒炎の支配者", "nameEn": "Ruler of the Black Flame",
      "code": "SV3", "series": "Scarlet & Violet", "type": "core", "total": 141, "printedTotal": 108,
      "releaseDate": "2023-07-28", "logo": "https://logo", "symbol": "https://symbol",
      "updatedAt": "2026-12-29T10:15:30Z"
    }
  """

  private const val CHARIZARD = """
    {
      "id": "base1-4", "game": "pokemon", "language": "en", "name": "Charizard", "nameEn": "Charizard",
      "number": "4", "printedNumber": "4/102", "sortOrder": 4, "rarity": "Rare Holo", "rarityCode": "★H",
      "artist": "Mitsuhiro Arita", "rules": [],
      "images": [{ "type": "front", "small": "https://s", "medium": "https://m", "large": "https://l" }],
      "expansion": { "id": "base1", "name": "Base", "nameEn": "Base", "code": "BS" },
      "variants": [{
        "name": "unlimitedHolofoil",
        "rawPrices": [
          {
            "condition": "NM", "low": 868.5, "market": 915.43, "currency": "USD",
            "trends": { "days7": { "priceChange": -16.59, "percentChange": -1.78 } }
          },
          { "condition": "DM", "currency": "USD" }
        ],
        "pricesFetchedAt": "2026-12-29T10:15:30Z",
        "nextPriceRefreshNotBefore": "2026-12-30T10:15:30Z"
      }],
      "attributes": {
        "game": "pokemon", "supertype": "Pokémon", "subtypes": ["Stage 2"], "types": ["Fire"],
        "hp": { "raw": "120", "value": 120 }, "level": "76", "evolvesFrom": ["Charmeleon"], "abilities": [],
        "attacks": [{ "cost": ["Fire"], "convertedEnergyCost": 1, "name": "Fire Spin", "damage": "100" }],
        "weaknesses": [{ "type": "Water", "value": "×2" }], "resistances": [], "retreatCost": ["Colorless"],
        "convertedRetreatCost": { "raw": "1", "value": 1 }, "nationalPokedexNumbers": [6]
      },
      "updatedAt": "2026-12-29T10:15:30Z"
    }
  """

  private const val DOUBLE_COLORLESS_ENERGY = """
    {
      "id": "base1-96", "game": "pokemon", "language": "en", "name": "Double Colorless Energy",
      "nameEn": "Double Colorless Energy", "number": "96", "rules": [], "images": [],
      "expansion": { "id": "base1", "name": "Base" },
      "variants": [{
        "name": "normal",
        "rawPrices": [],
        "pricesFetchedAt": "2026-12-29T10:15:30Z",
        "nextPriceRefreshNotBefore": "2026-12-30T10:15:30Z"
      }],
      "attributes": {
        "game": "pokemon", "supertype": "Energy", "subtypes": ["Special"], "types": [], "evolvesFrom": [],
        "abilities": [], "attacks": [], "weaknesses": [], "resistances": [], "retreatCost": [],
        "nationalPokedexNumbers": []
      },
      "updatedAt": "2026-12-29T10:15:30Z"
    }
  """

  /** Two games: Pokémon in English and Japanese, and one in English only with no graded prices or trends. */
  val Config = CatalogFixture(
    json = """
      {
        "games": [
          { "game": "pokemon", "languages": ["en", "ja"], "hasGradedPrices": true, "hasPriceTrends": true },
          { "game": "lorcana", "languages": ["en"] }
        ],
        "minimumAppVersion": 12
      }
    """,
    serializer = ConfigDto.serializer(),
  )

  /** The English Pokémon expansions `base1` and `sv3`. The second has no logo or symbol. */
  val Expansions = CatalogFixture(
    json = "[$BASE, $OBSIDIAN_FLAMES]",
    serializer = ListSerializer(ExpansionDto.serializer()),
  )

  /** The Japanese expansion `sv3_ja`. */
  val Expansion = CatalogFixture(
    json = RULER_OF_THE_BLACK_FLAME,
    serializer = ExpansionDto.serializer(),
  )

  /**
   * The only page of a list of two cards from `base1`. `base1-4` has raw prices, one of them with no numbers; `base1-96`
   * was fetched and has none.
   */
  val CardsPage = CatalogFixture(
    json = """
      {
        "items": [$CHARIZARD, $DOUBLE_COLORLESS_ENERGY],
        "page": 1, "pageSize": 100, "count": 2, "totalCount": 2
      }
    """,
    serializer = PageDto.serializer(CardDto.serializer()),
  )

  /** The Japanese card `sv3_ja-66`, with native text, an English translation, and raw and graded prices. */
  val JapaneseCard = CatalogFixture(
    json = """
      {
        "id": "sv3_ja-66", "game": "pokemon", "language": "ja", "name": "リザードンex", "nameEn": "Charizard ex",
        "number": "66", "printedNumber": "066/108", "sortOrder": 66, "rarity": "Double Rare", "rarityCode": "RR",
        "artist": "5ban Graphics", "rules": ["ルール1", "ルール2"],
        "images": [{ "type": "front", "small": "https://s", "medium": "https://m", "large": "https://l" }],
        "expansion": { "id": "sv3_ja", "name": "黒炎の支配者", "nameEn": "Ruler of the Black Flame", "code": "SV3" },
        "variants": [{
          "name": "holofoil",
          "rawPrices": [{ "condition": "NM", "market": 915.43, "currency": "USD" }],
          "gradedPrices": [{
            "company": "PSA", "grade": "9.5", "low": 2350.5, "mid": 2566.5, "high": 2650.5, "market": 2567.88,
            "currency": "USD"
          }],
          "pricesFetchedAt": "2026-12-29T10:15:30Z",
          "nextPriceRefreshNotBefore": "2026-12-30T10:15:30Z"
        }],
        "attributes": {
          "game": "pokemon", "supertype": "Pokémon", "subtypes": ["Stage 2", "ex"], "types": ["Darkness"],
          "hp": { "raw": "330", "value": 330 }, "evolvesFrom": ["Charmeleon"],
          "abilities": [{ "type": "特性", "name": "れんごくしはい", "text": "山札から" }],
          "attacks": [{
            "cost": ["Fire", "Fire"], "convertedEnergyCost": 2, "name": "バーニングダーク", "text": "追加",
            "damage": "180+"
          }],
          "weaknesses": [{ "type": "Grass", "value": "×2" }], "resistances": [],
          "retreatCost": ["Colorless", "Colorless"], "convertedRetreatCost": { "raw": "2", "value": 2 },
          "nationalPokedexNumbers": [6], "regulationMark": "G",
          "native": {
            "supertype": "ポケモン", "subtypes": ["2進化", "ex"], "types": ["悪"], "weaknessTypes": ["草"],
            "retreatCost": ["無色", "無色"], "attackCosts": [["炎", "炎"]], "evolvesFrom": ["リザード"],
            "rarity": "ダブルレア"
          },
          "translation": {
            "abilities": [{
              "name": "Infernal Reign", "text": "Search your deck for up to 3 Basic Fire Energy.", "type": "Ability"
            }],
            "attacks": [{
              "name": "Burning Darkness",
              "text": "This attack does 30 more damage for each Prize card your opponent has taken."
            }],
            "rules": [null, "When your Pokémon ex is Knocked Out, your opponent takes 2 Prize cards."]
          }
        },
        "updatedAt": "2026-12-29T10:15:30Z"
      }
    """,
    serializer = CardDto.serializer(),
  )

  /**
   * A made-up card of a game that this build does not know. Its attributes decode to
   * [app.deckbox.backend.contract.CardAttributesDto.Unknown], so [CatalogFixture.value] does not encode back to
   * [CatalogFixture.json].
   */
  val UnknownGameCard = CatalogFixture(
    json = """
      {
        "id": "digimon-1", "game": "digimon", "language": "en", "name": "Digimon card", "nameEn": "Digimon card",
        "number": "1", "rules": [], "images": [], "expansion": { "id": "digimon", "name": "Digimon expansion" },
        "variants": [{ "name": "normal" }], "attributes": { "game": "digimon", "level": 4 },
        "updatedAt": "2026-12-29T10:15:30Z"
      }
    """,
    serializer = CardDto.serializer(),
  )

  /** The answer to a batch for `base1-4` and the unknown `nope-1`. */
  val CardBatch = CatalogFixture(
    json = """{ "items": [$CHARIZARD], "missing": ["nope-1"] }""",
    serializer = CardBatchDto.serializer(),
  )

  /**
   * Prices for the unknown `nope-1` and for three cards that differ in what the response includes: `base1-4` has raw and
   * graded prices, `base1-96` was fetched and has neither, and `sv3-125` has raw prices, with graded ones left out. The
   * `normal` variant of `sv3-125` leaves out both.
   */
  val Prices = CatalogFixture(
    json = """
      {
        "cards": {
          "base1-4": {
            "unlimitedHolofoil": {
              "rawPrices": [{ "condition": "NM", "low": 868.5, "market": 915.43, "currency": "USD" }],
              "gradedPrices": [{ "company": "PSA", "grade": "9.5", "market": 2567.88, "currency": "USD" }],
              "pricesFetchedAt": "2026-12-29T10:15:30Z",
              "nextPriceRefreshNotBefore": "2026-12-30T10:15:30Z"
            }
          },
          "base1-96": {
            "normal": {
              "rawPrices": [],
              "gradedPrices": [],
              "pricesFetchedAt": "2026-12-29T10:15:30Z",
              "nextPriceRefreshNotBefore": "2026-12-30T10:15:30Z"
            }
          },
          "sv3-125": {
            "holofoil": {
              "rawPrices": [{ "condition": "NM", "market": 30.5, "currency": "USD" }],
              "pricesFetchedAt": "2026-12-29T10:15:30Z",
              "nextPriceRefreshNotBefore": "2026-12-30T10:15:30Z"
            },
            "normal": {}
          }
        },
        "missing": ["nope-1"]
      }
    """,
    serializer = PricesDto.serializer(),
  )
}
