package app.deckbox.network

/**
 * Hand-written responses in the shape pokemontcg.io v2 returns. The values are representative, not recorded.
 */
internal object Fixtures {

  private const val OBSIDIAN_FLAMES = """
    {
      "id": "sv3",
      "name": "Obsidian Flames",
      "series": "Scarlet & Violet",
      "printedTotal": 197,
      "total": 230,
      "legalities": { "unlimited": "Legal", "standard": "Legal", "expanded": "Legal" },
      "ptcgoCode": "OBF",
      "releaseDate": "2023/08/11",
      "updatedAt": "2023/08/11 15:00:00",
      "images": {
        "symbol": "https://images.pokemontcg.io/sv3/symbol.png",
        "logo": "https://images.pokemontcg.io/sv3/logo.png"
      }
    }
  """

  private const val BASE = """
    {
      "id": "base1",
      "name": "Base",
      "series": "Base",
      "printedTotal": 102,
      "total": 102,
      "legalities": { "unlimited": "Legal" },
      "releaseDate": "1999/01/09",
      "updatedAt": "2022/10/10 15:12:00",
      "images": {
        "symbol": "https://images.pokemontcg.io/base1/symbol.png",
        "logo": "https://images.pokemontcg.io/base1/logo.png"
      }
    }
  """

  private const val CHARIZARD_EX = """
    {
      "id": "sv3-125",
      "name": "Charizard ex",
      "supertype": "Pokémon",
      "subtypes": ["Stage 2", "Tera", "ex"],
      "hp": "330",
      "types": ["Darkness"],
      "evolvesFrom": "Charmeleon",
      "rules": ["When your Pokémon ex is Knocked Out, your opponent takes 2 Prize cards."],
      "abilities": [
        { "name": "Infernal Reign", "text": "Search your deck for up to 3 Basic Fire Energy.", "type": "Ability" }
      ],
      "attacks": [
        {
          "name": "Burning Darkness",
          "cost": ["Fire", "Fire"],
          "convertedEnergyCost": 2,
          "damage": "180+",
          "text": "This attack does 30 more damage for each Prize card your opponent has taken."
        }
      ],
      "weaknesses": [{ "type": "Grass", "value": "×2" }],
      "retreatCost": ["Colorless", "Colorless"],
      "convertedRetreatCost": 2,
      "set": $OBSIDIAN_FLAMES,
      "number": "125",
      "artist": "5ban Graphics",
      "rarity": "Double Rare",
      "nationalPokedexNumbers": [6],
      "legalities": { "unlimited": "Legal", "standard": "Legal", "expanded": "Legal" },
      "regulationMark": "G",
      "images": {
        "small": "https://images.pokemontcg.io/sv3/125.png",
        "large": "https://images.pokemontcg.io/sv3/125_hires.png"
      },
      "tcgplayer": {
        "url": "https://prices.pokemontcg.io/tcgplayer/sv3-125",
        "updatedAt": "2023/09/01",
        "prices": {
          "holofoil": { "low": 10.5, "mid": 14.25, "high": 99.99, "market": 13.4, "directLow": 12.75 }
        }
      },
      "cardmarket": {
        "url": "https://prices.pokemontcg.io/cardmarket/sv3-125",
        "updatedAt": "2023/09/02",
        "prices": {
          "averageSellPrice": 11.1,
          "lowPrice": 7.5,
          "trendPrice": 11.8,
          "germanProLow": 0.0,
          "suggestedPrice": 0.0,
          "reverseHoloSell": 0.0,
          "reverseHoloLow": 0.0,
          "reverseHoloTrend": 0.0,
          "lowPriceExPlus": 8.0,
          "avg1": 11.3,
          "avg7": 11.6,
          "avg30": 13.2,
          "reverseHoloAvg1": 0.0,
          "reverseHoloAvg7": 0.0,
          "reverseHoloAvg30": 0.0
        }
      }
    }
  """

  /** A trainer card with most of the optional fields absent. */
  private const val POTION = """
    {
      "id": "base1-94",
      "name": "Potion",
      "supertype": "Trainer",
      "rules": ["Remove up to 2 damage counters from 1 of your Pokémon."],
      "set": $BASE,
      "number": "94",
      "legalities": { "unlimited": "Legal" },
      "images": {
        "small": "https://images.pokemontcg.io/base1/94.png",
        "large": "https://images.pokemontcg.io/base1/94_hires.png"
      },
      "tcgplayer": {
        "url": "https://prices.pokemontcg.io/tcgplayer/base1-94",
        "updatedAt": "2023/09/01",
        "prices": {
          "normal": { "low": 0.1, "mid": 0.35, "high": 5.0, "market": 0.3, "directLow": null },
          "1stEditionNormal": { "market": 1.25 }
        }
      }
    }
  """

  /** `GET /cards` */
  const val CARDS =
    """{ "data": [$CHARIZARD_EX, $POTION], "page": 2, "pageSize": 2, "count": 2, "totalCount": 7 }"""

  /** `GET /sets` */
  const val SETS =
    """{ "data": [$OBSIDIAN_FLAMES, $BASE], "page": 1, "pageSize": 250, "count": 2, "totalCount": 2 }"""

  /** `GET /cards/{id}`, as the API sends it */
  const val CARD_ENVELOPE = """{ "data": $CHARIZARD_EX }"""

  /** The object inside [CARD_ENVELOPE] on its own, which the API does not send */
  const val CARD_BARE = CHARIZARD_EX

  /** `GET /sets/{id}`, as the API sends it */
  const val SET_ENVELOPE = """{ "data": $OBSIDIAN_FLAMES }"""

  /** The object inside [SET_ENVELOPE] on its own, which the API does not send */
  const val SET_BARE = OBSIDIAN_FLAMES
}
