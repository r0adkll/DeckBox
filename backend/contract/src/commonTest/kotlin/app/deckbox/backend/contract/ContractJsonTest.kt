package app.deckbox.backend.contract

import assertk.all
import assertk.assertFailure
import assertk.assertThat
import assertk.assertions.containsNone
import assertk.assertions.containsOnly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isInstanceOf
import assertk.assertions.isNotNull
import assertk.assertions.isNull
import assertk.assertions.prop
import kotlin.test.Test
import kotlinx.serialization.SerializationException
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject

class ContractJsonTest {

  // region Round trips

  @Test
  fun `cards round trip`() {
    assertRoundTrips(FullCard)
    assertRoundTrips(MinimalCard)
  }

  @Test
  fun `a page round trips`() {
    assertRoundTrips(
      PageDto(
        items = listOf(FullCard, MinimalCard),
        page = 1,
        pageSize = 100,
        count = 2,
        totalCount = 102,
        nextPage = 3,
      ),
    )
    assertRoundTrips(
      PageDto(
        items = emptyList<ExpansionDto>(),
        page = 4,
        pageSize = 100,
        count = 0,
        totalCount = 102,
        nextPage = null,
      ),
    )
  }

  @Test
  fun `expansions round trip`() {
    assertRoundTrips(FullExpansion)
    assertRoundTrips(
      ExpansionDto(
        id = "base1",
        game = "pokemon",
        language = "en",
        name = "Base",
        nameEn = null,
        code = null,
        series = null,
        type = null,
        total = null,
        printedTotal = null,
        releaseDate = null,
        logo = null,
        symbol = null,
        updatedAt = FetchedAt,
      ),
    )
    assertRoundTrips(ExpansionRefDto(id = "base1", name = "Base"))
  }

  @Test
  fun `variants and their parts round trip`() {
    assertRoundTrips(FullVariant)
    assertRoundTrips(VariantDto(name = "normal"))
    assertRoundTrips(VariantAttributesDto())
    assertRoundTrips(FrontImage)
  }

  @Test
  fun `prices round trip`() {
    assertRoundTrips(FullRawPrice)
    assertRoundTrips(RawPriceDto(condition = "DM", low = null, market = null, currency = "JPY"))
    assertRoundTrips(FullGradedPrice)
    assertRoundTrips(
      GradedPriceDto(
        company = "CGC",
        grade = "10",
        low = null,
        mid = null,
        high = null,
        market = null,
        currency = "JPY",
      ),
    )
    assertRoundTrips(FullTrends)
    assertRoundTrips(TrendsDto(days7 = TrendDto(percentChange = -1.78), days90 = TrendDto()))
  }

  @Test
  fun `the config round trips`() {
    val game = GameConfigDto("pokemon", listOf("en", "ja"), hasGradedPrices = true, hasPriceTrends = true)
    assertRoundTrips(ConfigDto(games = listOf(game), minimumAppVersion = 12))
    assertRoundTrips(ConfigDto(games = listOf(GameConfigDto("lorcana", listOf("en")))))
  }

  @Test
  fun `an error round trips`() {
    assertRoundTrips(ErrorDto(code = "not_found", message = "Not Found"))
  }

  @Test
  fun `batches round trip`() {
    assertRoundTrips(BatchRequestDto(ids = listOf("base1-4", "sv3-125")))
    assertRoundTrips(CardBatchDto(items = listOf(FullCard), missing = listOf("nope-1")))
    assertRoundTrips(CardBatchDto(items = emptyList()))
    val prices = VariantPricesDto(listOf(FullRawPrice), listOf(FullGradedPrice), FetchedAt, RefreshAt)
    assertRoundTrips(PricesDto(cards = mapOf("base1-4" to mapOf("holofoil" to prices)), missing = listOf("nope-1")))
    assertRoundTrips(PricesDto(cards = mapOf("base1-4" to emptyMap())))
  }

  @Test
  fun `attributes round trip`() {
    assertRoundTrips<CardAttributesDto>(FullPokemon)
    assertRoundTrips<CardAttributesDto>(CardAttributesDto.Unknown)
    assertRoundTrips(PokemonNativeTextDto())
    assertRoundTrips(PokemonTranslationDto())
    assertRoundTrips(TranslatedTextDto())
    assertRoundTrips(StatDto(raw = "*", value = null))
  }

  // endregion

  // region Absent and empty

  @Test
  fun `absent and empty price lists stay different`() {
    val absent = VariantDto(name = "normal")
    val empty = absent.copy(rawPrices = emptyList(), gradedPrices = emptyList(), pricesFetchedAt = FetchedAt)
    val rawOnly = empty.copy(gradedPrices = null)

    assertThat(encodeToObject(absent).keys).containsOnly("name")
    assertThat(encodeToObject(empty).keys).containsOnly("name", "rawPrices", "gradedPrices", "pricesFetchedAt")
    assertThat(encodeToObject(rawOnly).keys).containsOnly("name", "rawPrices", "pricesFetchedAt")

    assertThat(roundTrip(absent)).all {
      prop(VariantDto::rawPrices).isNull()
      prop(VariantDto::gradedPrices).isNull()
    }
    assertThat(roundTrip(empty)).all {
      prop(VariantDto::rawPrices).isNotNull().isEmpty()
      prop(VariantDto::gradedPrices).isNotNull().isEmpty()
    }
    assertThat(roundTrip(rawOnly)).all {
      prop(VariantDto::rawPrices).isNotNull().isEmpty()
      prop(VariantDto::gradedPrices).isNull()
    }
  }

  @Test
  fun `absent and empty price lists stay different in a price response`() {
    val variants = mapOf(
      "absent" to VariantPricesDto(),
      "empty" to VariantPricesDto(rawPrices = emptyList(), gradedPrices = emptyList(), pricesFetchedAt = FetchedAt),
    )
    assertRoundTrips(PricesDto(cards = mapOf("base1-4" to variants)))
    assertThat(encodeToObject(variants.getValue("absent"))).isEmpty()
  }

  @Test
  fun `null properties are left out and read back as null`() {
    val card = encodeToObject(MinimalCard)

    assertThat(card.keys).containsNone("nameEn", "printedNumber", "sortOrder", "rarity", "rarityCode", "artist")
    assertThat(ContractJson.decodeFromString<CardDto>(card.toString())).isEqualTo(MinimalCard)
  }

  @Test
  fun `a property sent as null reads as null`() {
    val json = """{"condition":"NM","low":null,"market":null,"currency":"USD","trends":null}"""
    assertThat(ContractJson.decodeFromString<RawPriceDto>(json))
      .isEqualTo(RawPriceDto(condition = "NM", low = null, market = null, currency = "USD"))
  }

  @Test
  fun `an unknown canonical value in a list keeps its position`() {
    val attributes = encodeToObject<CardAttributesDto>(FullPokemon)

    assertThat(attributes["types"].toString()).isEqualTo("""[null,"Fire"]""")
    assertThat(attributes["retreatCost"].toString()).isEqualTo("""["Colorless",null]""")
  }

  // endregion

  // region Compatibility

  @Test
  fun `attributes name their game`() {
    assertThat(encodeToObject<CardAttributesDto>(FullPokemon)["game"]).isEqualTo(JsonPrimitive("pokemon"))
  }

  @Test
  fun `attributes of an unknown game decode to Unknown`() {
    listOf(
      """{"game":"digimon"}""",
      """{"game":"digimon","digivolveCost":3,"effects":[{"text":"x"}]}""",
      """{"effects":[{"game":"pokemon"}],"game":"digimon"}""",
    ).forEach { json ->
      assertThat(ContractJson.decodeFromString<CardAttributesDto>(json)).isEqualTo(CardAttributesDto.Unknown)
    }
  }

  @Test
  fun `a card of an unknown game keeps everything but its attributes`() {
    val card = JsonObject(
      encodeToObject(FullCard) + mapOf(
        "game" to JsonPrimitive("digimon"),
        "attributes" to ContractJson.parseToJsonElement("""{"game":"digimon","level":4}"""),
      ),
    )

    assertThat(ContractJson.decodeFromString<CardDto>(card.toString()))
      .isEqualTo(FullCard.copy(game = "digimon", attributes = CardAttributesDto.Unknown))
  }

  @Test
  fun `attributes without a game do not decode`() {
    val json = JsonObject(encodeToObject<CardAttributesDto>(FullPokemon) - "game").toString()
    assertFailure {
      val _ = ContractJson.decodeFromString<CardAttributesDto>(json)
    }.isInstanceOf<SerializationException>()
  }

  @Test
  fun `unknown keys are ignored at every level`() {
    val card = withUnknownKeys(encodeToObject(FullCard.copy(legalities = emptyMap())))
    assertThat(ContractJson.decodeFromString<CardDto>(card.toString())).isEqualTo(
      FullCard.copy(legalities = emptyMap()),
    )

    val expansion = JsonObject(encodeToObject(FullExpansion) + ("future" to JsonPrimitive(1)))
    assertThat(ContractJson.decodeFromString<ExpansionDto>(expansion.toString())).isEqualTo(FullExpansion)
  }

  @Test
  fun `only the card says that canonical values are incomplete`() {
    val card = encodeToObject(FullCard)

    assertThat(card["canonicalIncomplete"]).isEqualTo(JsonPrimitive(true))
    assertThat(card.getValue("attributes").jsonObject.keys).containsNone("canonicalIncomplete")
  }

  /** Pins the names and formats that both sides rely on, which a round trip alone does not. */
  @Test
  fun `a page of cards has the documented shape`() {
    val json = """
      {
        "items": [{
          "id": "base1-4", "game": "pokemon", "language": "en", "name": "Charizard", "nameEn": "Charizard",
          "number": "4", "printedNumber": "4/102", "sortOrder": 4, "rarity": "Rare Holo", "rarityCode": "★H",
          "artist": "Mitsuhiro Arita", "rules": [],
          "images": [{ "type": "front", "small": "https://s", "medium": "https://m", "large": "https://l" }],
          "expansion": { "id": "base1", "name": "Base", "nameEn": "Base", "code": "BS" },
          "variants": [{
            "name": "unlimitedHolofoil",
            "rawPrices": [{
              "condition": "NM", "low": 868.5, "market": 915.43, "currency": "USD",
              "trends": { "days7": { "priceChange": -16.59, "percentChange": -1.78 } }
            }],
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
        }],
        "page": 1, "pageSize": 100, "count": 1, "totalCount": 1
      }
    """

    val page = ContractJson.decodeFromString<PageDto<CardDto>>(json)

    // Decoding ignores a key it does not know, so a renamed property only shows when the page is written again.
    assertThat(ContractJson.encodeToJsonElement(PageDto.serializer(CardDto.serializer()), page))
      .isEqualTo(ContractJson.parseToJsonElement(json))
  }

  @Test
  fun `an expansion has the documented shape`() {
    val json = """
      {
        "id": "base1", "game": "pokemon", "language": "en", "name": "Base", "nameEn": "Base", "code": "BS",
        "series": "Base", "type": "core", "total": 102, "printedTotal": 102, "releaseDate": "1999-01-09",
        "logo": "https://logo", "symbol": "https://symbol", "isOnlineOnly": true, "attributes": { "block": "Base" },
        "updatedAt": "2026-12-29T10:15:30Z"
      }
    """
    val expansion = ContractJson.decodeFromString<ExpansionDto>(json)
    assertThat(encodeToObject(expansion)).isEqualTo(ContractJson.parseToJsonElement(json))
  }

  // endregion

  private fun withUnknownKeys(element: JsonElement): JsonElement = when (element) {
    is JsonObject -> JsonObject(
      element.mapValues { withUnknownKeys(it.value) } + ("future" to JsonObject(mapOf("a" to JsonPrimitive(1)))),
    )
    is JsonArray -> JsonArray(element.map(::withUnknownKeys))
    else -> element
  }

  private inline fun <reified T> encodeToObject(value: T): JsonObject =
    ContractJson.parseToJsonElement(ContractJson.encodeToString(value)).jsonObject

  private inline fun <reified T> roundTrip(value: T): T =
    ContractJson.decodeFromString(ContractJson.encodeToString(value))

  private inline fun <reified T> assertRoundTrips(value: T) {
    assertThat(roundTrip(value)).isEqualTo(value)
  }
}
