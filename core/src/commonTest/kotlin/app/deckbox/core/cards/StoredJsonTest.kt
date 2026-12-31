package app.deckbox.core.cards

import assertk.assertFailure
import assertk.assertThat
import assertk.assertions.contains
import assertk.assertions.containsNone
import assertk.assertions.containsOnly
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isInstanceOf
import assertk.assertions.isNotEqualTo
import assertk.assertions.isNull
import kotlin.test.Test
import kotlin.time.Instant
import kotlinx.serialization.SerializationException
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

class StoredJsonTest {

  @Test
  fun `attributes round trip with the game as discriminator`() {
    val json = StoredJson.encodeToString<CardAttributes>(JapaneseAttributes)

    val stored = StoredJson.parseToJsonElement(json).jsonObject
    assertThat(stored["game"]?.jsonPrimitive?.content).isEqualTo("pokemon")
    assertThat(StoredJson.decodeFromString<CardAttributes>(json)).isEqualTo(JapaneseAttributes)
  }

  @Test
  fun `unreadable attributes round trip under their own discriminator`() {
    val json = StoredJson.encodeToString<CardAttributes>(CardAttributes.Unreadable)

    assertThat(json).isEqualTo("""{"game":"unreadable"}""")
    assertThat(StoredJson.decodeFromString<CardAttributes>(json)).isEqualTo(CardAttributes.Unreadable)
    assertThat(StoredJson.decodeFromString<CardAttributes>("""{"game":"unreadable","future":1}"""))
      .isEqualTo(CardAttributes.Unreadable)
  }

  @Test
  fun `a card with unreadable attributes round trips`() {
    val card = JapaneseCard.copy(attributes = CardAttributes.Unreadable, variants = emptyList())
    assertThat(StoredJson.decodeFromString<Card>(StoredJson.encodeToString(card))).isEqualTo(card)
  }

  @Test
  fun `attributes of an unknown or missing game do not decode`() {
    val body = StoredJson.encodeToString<CardAttributes>(JapaneseAttributes)
    val unknown = body.replace("\"game\":\"pokemon\"", "\"game\":\"digimon\"")
    val missing = body.replace("\"game\":\"pokemon\",", "")
    listOf(unknown, missing).forEach { json ->
      assertFailure { val _ = StoredJson.decodeFromString<CardAttributes>(json) }.isInstanceOf<SerializationException>()
    }
  }

  @Test
  fun `attributes stored before the defaulted properties existed decode`() {
    val decoded = StoredJson.decodeFromString<CardAttributes>(oldAttributes()) as CardAttributes.Pokemon

    assertThat(decoded.subtypes).isEqualTo(listOf<String?>("Basic"))
    assertThat(decoded.native).isNull()
    assertThat(decoded.translation).isNull()
    assertThat(decoded.canonicalIncomplete).isFalse()
  }

  @Test
  fun `native text and translations decode from any subset of their properties`() {
    val decoded = StoredJson.decodeFromString<CardAttributes>(
      oldAttributes(""", "native": { "types": ["炎"] }, "translation": { "attacks": [null, { "name": "Tackle" }] }"""),
    ) as CardAttributes.Pokemon

    assertThat(decoded.native).isEqualTo(PokemonNativeText(types = listOf("炎")))
    assertThat(decoded.translation).isEqualTo(
      PokemonTranslation(attacks = listOf(null, TranslatedText(name = "Tackle"))),
    )
    assertThat(StoredJson.decodeFromString<PokemonNativeText>("{}")).isEqualTo(PokemonNativeText())
    assertThat(StoredJson.decodeFromString<PokemonTranslation>("{}")).isEqualTo(PokemonTranslation())
    assertThat(StoredJson.decodeFromString<TranslatedText>("{}")).isEqualTo(TranslatedText())
  }

  @Test
  fun `a nullable property without a default is required`() {
    val json = oldAttributes().replace("\"hp\": null,", "")
    assertThat(json).isNotEqualTo(oldAttributes())
    assertFailure { val _ = StoredJson.decodeFromString<CardAttributes>(json) }.isInstanceOf<SerializationException>()
  }

  @Test
  fun `an unknown value in a list keeps its position`() {
    val json = StoredJson.encodeToString<CardAttributes>(
      JapaneseAttributes.copy(types = listOf(null, "Fire"), evolvesFrom = listOf(null)),
    )
    val stored = StoredJson.parseToJsonElement(json).jsonObject
    assertThat(stored["types"].toString()).isEqualTo("""[null,"Fire"]""")

    val decoded = StoredJson.decodeFromString<CardAttributes>(json) as CardAttributes.Pokemon
    assertThat(decoded.types).isEqualTo(listOf(null, "Fire"))
    assertThat(decoded.evolvesFrom).isEqualTo(listOf<String?>(null))
  }

  @Test
  fun `unknown keys are ignored at every level`() {
    val json = StoredJson.encodeToString<CardAttributes>(JapaneseAttributes)
      .replace("\"supertype\":", "\"future\":{\"a\":[1]},\"supertype\":")
      .replace("\"raw\":", "\"future\":true,\"raw\":")
    assertThat(json).contains("\"future\":true")

    assertThat(StoredJson.decodeFromString<CardAttributes>(json)).isEqualTo(JapaneseAttributes)
  }

  @Test
  fun `a stat that is not a number keeps its text`() {
    val stat = Stat(raw = "*", value = null)
    assertThat(StoredJson.decodeFromString<Stat>(StoredJson.encodeToString(stat))).isEqualTo(stat)
  }

  @Test
  fun `a card round trips`() {
    val json = StoredJson.encodeToString(JapaneseCard)
    assertThat(StoredJson.decodeFromString<Card>(json)).isEqualTo(JapaneseCard)
  }

  @Test
  fun `a stored card names its game and language only in its key`() {
    val stored = StoredJson.parseToJsonElement(StoredJson.encodeToString(JapaneseCard)).jsonObject
    assertThat(stored["key"]?.jsonPrimitive?.content).isEqualTo("pokemon:ja:sv3_ja-66")
    assertThat(stored.keys).containsNone("game", "language")
  }

  @Test
  fun `a stored card has no prices and reads back as never fetched`() {
    val raw = Price.Raw(condition = "NM", market = 1.0, low = null, currency = "JPY")
    val graded = Price.Graded("PSA", "10", market = 9.0, low = null, mid = null, high = null, currency = "JPY")
    val priced = JapaneseCard.copy(
      variants = JapaneseCard.variants.map {
        it.copy(
          rawPrices = listOf(raw),
          gradedPrices = listOf(graded),
          pricesFetchedAt = Instant.fromEpochSeconds(1),
        )
      },
    )

    val json = StoredJson.encodeToString(priced)

    val variant = StoredJson.parseToJsonElement(json).jsonObject.getValue("variants").jsonArray.single().jsonObject
    assertThat(variant.keys).containsOnly("name", "images", "attributes")
    val decoded = StoredJson.decodeFromString<Card>(json)
    assertThat(decoded).isEqualTo(JapaneseCard)
    assertThat(decoded.variants.single().rawPrices).isNull()
  }

  @Test
  fun `the stored columns of a card round trip`() {
    val images = JapaneseCard.images
    assertThat(StoredJson.decodeFromString<List<CardImage>>(StoredJson.encodeToString(images))).isEqualTo(images)

    val legalities = JapaneseCard.legalities
    val json = StoredJson.encodeToString(legalities)
    assertThat(json).isEqualTo("""{"standard":"banned"}""")
    assertThat(StoredJson.decodeFromString<Map<String, Legality>>(json)).isEqualTo(legalities)
  }

  @Test
  fun `variant attributes decode leniently`() {
    assertThat(StoredJson.decodeFromString<VariantAttributes>("{}")).isEqualTo(VariantAttributes())
    assertThat(StoredJson.decodeFromString<VariantAttributes>("""{"borderColor":"black","future":1}"""))
      .isEqualTo(VariantAttributes(borderColor = "black"))
  }

  @Test
  fun `raw prices round trip`() {
    val prices = listOf(
      Price.Raw(
        condition = "NM",
        market = 915.43,
        low = 868.0,
        currency = "USD",
        trends = Trends,
        isPerfect = true,
        isSigned = true,
        isError = true,
      ),
      Price.Raw(condition = "DM", market = null, low = null, currency = "JPY"),
    )
    assertThat(StoredJson.decodeFromString<List<Price.Raw>>(StoredJson.encodeToString(prices))).isEqualTo(prices)
  }

  @Test
  fun `graded prices round trip`() {
    val prices = listOf(
      Price.Graded(
        company = "PSA",
        grade = "10",
        market = 2567.88,
        low = 2350.0,
        mid = 2566.0,
        high = 2650.0,
        currency = "USD",
        trends = Trends,
        isPerfect = true,
        isSigned = true,
        isError = true,
      ),
      Price.Graded(
        company = "CGC",
        grade = "9.5",
        market = null,
        low = null,
        mid = null,
        high = null,
        currency = "JPY",
      ),
    )
    assertThat(StoredJson.decodeFromString<List<Price.Graded>>(StoredJson.encodeToString(prices))).isEqualTo(prices)
  }

  @Test
  fun `a price with only its required properties decodes`() {
    val expected = Price.Raw(condition = "NM", market = null, low = null, currency = "USD")
    val json = """{"condition":"NM","market":null,"low":null,"currency":"USD","future":1}"""
    assertThat(StoredJson.decodeFromString<Price.Raw>(json)).isEqualTo(expected)
  }

  @Test
  fun `trends decode from any subset of windows and numbers`() {
    assertThat(StoredJson.decodeFromString<PriceTrends>("{}")).isEqualTo(PriceTrends())
    assertThat(StoredJson.decodeFromString<PriceTrends>("""{"days7":{"percentChange":-1.78},"days90":{}}"""))
      .isEqualTo(PriceTrends(days7 = PriceTrend(percentChange = -1.78), days90 = PriceTrend()))
  }

  /** Attributes with none of the properties that have a default, plus [extra]. */
  private fun oldAttributes(extra: String = ""): String =
    """
    {
      "game": "pokemon", "supertype": "Pokémon", "subtypes": ["Basic"], "types": [], "hp": null, "level": null,
      "evolvesFrom": [], "ancientTrait": null, "abilities": [], "attacks": [], "weaknesses": [], "resistances": [],
      "retreatCost": [], "convertedRetreatCost": null, "nationalPokedexNumbers": [], "flavorText": null,
      "regulationMark": null $extra
    }
    """

  private companion object {
    // A different number in each window, so windows that are swapped do not compare equal.
    val Trends = PriceTrends(
      days1 = PriceTrend(priceChange = 0.0, percentChange = 0.1),
      days7 = PriceTrend(priceChange = -16.59, percentChange = -1.78),
      days14 = PriceTrend(priceChange = 14.0, percentChange = 1.4),
      days30 = PriceTrend(priceChange = null, percentChange = 3.0),
      days90 = PriceTrend(priceChange = 90.0, percentChange = null),
      days180 = PriceTrend(priceChange = 180.0, percentChange = 18.0),
    )
  }
}
