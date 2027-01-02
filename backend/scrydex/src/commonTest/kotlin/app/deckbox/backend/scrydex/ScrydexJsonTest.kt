package app.deckbox.backend.scrydex

import app.deckbox.backend.scrydex.dto.ScrydexExpansion
import app.deckbox.backend.scrydex.dto.ScrydexImage
import app.deckbox.backend.scrydex.dto.ScrydexJson
import app.deckbox.backend.scrydex.dto.ScrydexPokemonCard
import app.deckbox.backend.scrydex.dto.ScrydexPokemonCard.Ability
import app.deckbox.backend.scrydex.dto.ScrydexPokemonCard.Attack
import app.deckbox.backend.scrydex.dto.ScrydexPokemonCard.Legality
import app.deckbox.backend.scrydex.dto.ScrydexPokemonCard.TypeEffect
import app.deckbox.backend.scrydex.dto.ScrydexPrice
import app.deckbox.backend.scrydex.dto.ScrydexUsage
import app.deckbox.backend.scrydex.dto.ScrydexVariant
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isNotNull
import assertk.assertions.isNull
import kotlin.test.Test
import kotlin.time.Instant

class ScrydexJsonTest {

  @Test
  fun anEnglishCard() {
    assertThat(card(Fixtures.englishCard)).isEqualTo(
      ScrydexPokemonCard(
        id = "zz1-7",
        name = "Inkwell Moth",
        number = "7",
        printedNumber = "7/12",
        expansionSortOrder = 7,
        rarity = "Common",
        rarityCode = "C",
        artist = "Nobody",
        language = "English",
        languageCode = "EN",
        supertype = "Pokémon",
        subtypes = listOf("Stage 1"),
        types = listOf("Grass"),
        hp = "70",
        evolvesFrom = listOf("Paper Grub"),
        abilities = listOf(Ability("Ability", "Blot", "An invented ability.")),
        attacks = listOf(
          Attack(listOf("Grass", "Colorless"), "2", "Smudge", text = null, damage = "30+"),
          Attack(listOf("Colorless"), "1", "Fold", text = "", damage = null),
        ),
        weaknesses = listOf(TypeEffect("Fire", "×2")),
        retreatCost = listOf("Colorless"),
        convertedRetreatCost = "1",
        nationalPokedexNumbers = listOf(99901),
        flavorText = "It was never printed.",
        regulationMark = "Q",
        legalities = listOf(Legality("Standard", "Legal"), Legality("Expanded", "Not Legal")),
        images = listOf(
          ScrydexImage(
            type = "front",
            small = "https://images.example/zz1-7/small",
            medium = "https://images.example/zz1-7/medium",
            large = "https://images.example/zz1-7/large",
          ),
        ),
        expansion = ScrydexPokemonCard.Expansion(id = "zz1", name = "Paper Harbor", code = "PHB"),
        variants = listOf(
          ScrydexVariant(
            name = "normal",
            prices = listOf(
              ScrydexPrice(type = "raw", condition = "NM", low = 1.11, market = 2.22, currency = "USD"),
              ScrydexPrice(type = "raw", condition = "LP", isSigned = true, market = 3.0, currency = "USD"),
            ),
          ),
          // The space at the end is part of the key
          ScrydexVariant(name = "inventedStampHolofoil "),
        ),
      ),
    )
  }

  @Test
  fun aJapaneseCardHasItsTranslationAndBothCurrencies() {
    val card = card(Fixtures.japaneseCard)

    assertThat(card.name).isEqualTo("ダミーカード")
    assertThat(card.translation?.en).isEqualTo(
      ScrydexPokemonCard.English(
        name = "Dummy Card",
        rarity = "Common",
        supertype = "Pokémon",
        subtypes = listOf("Basic"),
        attacks = listOf(Attack(cost = listOf("Water"), name = "Trial", damage = "")),
      ),
    )
    assertThat(card.expansion?.translation?.en?.name).isEqualTo("Specimen")
    assertThat(card.variants.single().prices.map { it.condition to it.currency })
      .containsExactly("NM" to "JPY", "NM" to "USD")
  }

  @Test
  fun aCardOfWhichOnlyTheIdIsKnown() {
    assertThat(card("""{"id": "zz1-8", "number": null, "brand_new_field": {"a": [1]}}"""))
      .isEqualTo(ScrydexPokemonCard(id = "zz1-8"))
  }

  @Test
  fun everyStatCanBeANumberOrAText() {
    val numbers = card("""{"id": "a", "hp": 70, "level": 12, "number": 5, "converted_retreat_cost": 0}""")
    val texts = card("""{"id": "a", "hp": "70", "level": "12", "number": "5", "converted_retreat_cost": "0"}""")

    assertThat(numbers).isEqualTo(texts)
    assertThat(numbers).isEqualTo(
      ScrydexPokemonCard(id = "a", hp = "70", level = "12", number = "5", convertedRetreatCost = "0"),
    )
  }

  @Test
  fun evolvesFromCanBeAListATextOrNull() {
    fun evolvesFrom(json: String) = card("""{"id": "a", "evolves_from": $json}""").evolvesFrom

    assertThat(evolvesFrom("""["Paper Grub", "Ink Grub"]""")).containsExactly("Paper Grub", "Ink Grub")
    assertThat(evolvesFrom(""""Paper Grub"""")).containsExactly("Paper Grub")
    assertThat(evolvesFrom("null")).isEmpty()
  }

  /** So that the texts after it stay lined up with their translations. */
  @Test
  fun aNullInAListOfTextsKeepsItsPlace() {
    assertThat(card("""{"id": "a", "rules": ["One", null, "Three"]}""").rules).containsExactly("One", "", "Three")
  }

  @Test
  fun oddValuesDoNotLoseTheCard() {
    val card = card(
      """
        {
          "id": 7,
          "expansion_sort_order": 7.0,
          "national_pokedex_numbers": [1, null, "2", 3.0, "?"],
          "attacks": [null, {"name": "Smudge", "converted_energy_cost": "2+"}],
          "abilities": [null],
          "expansion": {"name": "Paper Harbor"},
          "variants": [
            null,
            {"name": null, "prices": [null, {"low": "", "market": "1.5", "mid": "n/a", "high": "NaN"}]}
          ]
        }
      """.trimIndent(),
    )

    assertThat(card).isEqualTo(
      ScrydexPokemonCard(
        id = "7",
        expansionSortOrder = 7,
        nationalPokedexNumbers = listOf(1, 2, 3),
        attacks = listOf(Attack(name = "Smudge", convertedEnergyCost = "2+")),
        expansion = ScrydexPokemonCard.Expansion(name = "Paper Harbor"),
        variants = listOf(ScrydexVariant(prices = listOf(ScrydexPrice(market = 1.5)))),
      ),
    )
  }

  @Test
  fun aWholeNumberThatIsNoneIsNull() {
    for (value in listOf("7.5", "\"\"", "\"seven\"", "99999999999", "{}", "null")) {
      assertThat(card("""{"id": "a", "expansion_sort_order": $value}""").expansionSortOrder).isNull()
    }
  }

  @Test
  fun aGradedPriceWithTrends() {
    val json = """
      {
        "type": "graded", "company": "PSA", "grade": "10", "is_perfect": true, "low": 1, "mid": 2, "high": 3,
        "market": 2.5, "currency": "USD",
        "trends": {"days_1": {"price_change": 0.5, "percent_change": -1.5}, "days_180": {"price_change": null}}
      }
    """.trimIndent()

    assertThat(ScrydexJson.decodeFromString<ScrydexPrice>(json)).isEqualTo(
      ScrydexPrice(
        type = "graded",
        company = "PSA",
        grade = "10",
        isPerfect = true,
        low = 1.0,
        mid = 2.0,
        high = 3.0,
        market = 2.5,
        currency = "USD",
        trends = ScrydexPrice.Trends(
          days1 = ScrydexPrice.Trend(0.5, -1.5),
          days180 = ScrydexPrice.Trend(),
        ),
      ),
    )
  }

  @Test
  fun anExpansion() {
    assertThat(ScrydexJson.decodeFromString<ScrydexExpansion>(Fixtures.expansion)).isEqualTo(
      ScrydexExpansion(
        id = "zz2_ja",
        name = "みほん",
        series = "Imaginary",
        total = 5,
        printedTotal = 4,
        language = "Japanese",
        languageCode = "JA",
        releaseDate = "2001/02/03",
        isOnlineOnly = false,
        translation = ScrydexExpansion.Translation(ScrydexExpansion.English("Specimen")),
      ),
    )
  }

  @Test
  fun aPeriodThatCannotBeReadIsNull() {
    val usage = ScrydexJson.decodeFromString<ScrydexUsage>(
      """{"credits_remaining": 1, "period_start": "soon", "period_end": "2001-03-03T04:05:06.789Z"}""",
    )

    assertThat(usage.creditsRemaining).isEqualTo(1)
    assertThat(usage.totalCreditsConsumed).isNull()
    assertThat(usage.periodStart).isNull()
    assertThat(usage.periodEnd).isNotNull().isEqualTo(Instant.parse("2001-03-03T04:05:06.789Z"))
  }

  private fun card(json: String) = ScrydexJson.decodeFromString<ScrydexPokemonCard>(json)
}
