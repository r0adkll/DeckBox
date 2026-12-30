package app.deckbox.core.cards

import assertk.assertFailure
import assertk.assertThat
import assertk.assertions.contains
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isInstanceOf
import assertk.assertions.isNotNull
import assertk.assertions.isNull
import kotlin.test.Test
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
  fun `attributes of an unknown or missing game do not decode`() {
    val body = StoredJson.encodeToString<CardAttributes>(JapaneseAttributes)
    val unknown = body.replace("\"game\":\"pokemon\"", "\"game\":\"digimon\"")
    val missing = body.replace("\"game\":\"pokemon\",", "")
    listOf(unknown, missing).forEach { json ->
      assertFailure { StoredJson.decodeFromString<CardAttributes>(json) }.isInstanceOf<SerializationException>()
    }
  }

  @Test
  fun `attributes stored without the optional properties decode`() {
    val decoded = StoredJson.decodeFromString<CardAttributes>(
      """
      {
        "game": "pokemon", "subtypes": ["Basic"], "types": [], "evolvesFrom": [], "abilities": [],
        "attacks": [{ "cost": [], "name": "Tackle" }], "weaknesses": [{ "value": "×2" }], "resistances": [],
        "retreatCost": [], "nationalPokedexNumbers": []
      }
      """,
    ) as CardAttributes.Pokemon

    assertThat(decoded.supertype).isNull()
    assertThat(decoded.hp).isNull()
    assertThat(decoded.native).isNull()
    assertThat(decoded.canonicalIncomplete).isFalse()
    assertThat(decoded.attacks.single().damage).isNull()
    assertThat(decoded.weaknesses.single().type).isNull()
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
  fun `a stored card holds everything but its prices`() {
    val price = Price.Raw(condition = "NM", market = 1.0, low = null, currency = "JPY")
    val priced = JapaneseCard.copy(variants = JapaneseCard.variants.map { it.copy(prices = listOf(price)) })

    val json = StoredJson.encodeToString(priced)

    val variant = StoredJson.parseToJsonElement(json).jsonObject["variants"]?.jsonArray?.single()?.jsonObject
    assertThat(variant).isNotNull()
    assertThat(variant?.get("prices")).isNull()
    assertThat(StoredJson.decodeFromString<Card>(json)).isEqualTo(JapaneseCard)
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
    assertThat(StoredJson.decodeFromString<Price.Raw>("""{"condition":"NM","currency":"USD","future":1}"""))
      .isEqualTo(expected)
  }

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
