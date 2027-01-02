package app.deckbox.backend.scrydex.mapper

import app.deckbox.backend.contract.GradedPriceDto
import app.deckbox.backend.contract.ImageDto
import app.deckbox.backend.contract.RawPriceDto
import app.deckbox.backend.contract.TrendDto
import app.deckbox.backend.contract.TrendsDto
import app.deckbox.backend.contract.VariantDto
import app.deckbox.backend.scrydex.Fixtures
import app.deckbox.backend.scrydex.dto.ScrydexImage
import app.deckbox.backend.scrydex.dto.ScrydexJson
import app.deckbox.backend.scrydex.dto.ScrydexPokemonCard
import app.deckbox.backend.scrydex.dto.ScrydexPrice
import app.deckbox.backend.scrydex.dto.ScrydexVariant
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEqualTo
import assertk.assertions.isNotNull
import assertk.assertions.isNull
import kotlin.test.Test
import kotlin.time.Duration.Companion.hours

/** Variants and their prices. Design 0002, "Prices on the wire". */
class PricesTest {

  private val nearMint = ScrydexPrice(type = "raw", condition = "NM", low = 1.5, market = 2.5, currency = "USD")
  private val graded = ScrydexPrice(type = "graded", company = "PSA", grade = "10", market = 9.5, currency = "USD")

  private fun card(vararg prices: ScrydexPrice) =
    EnglishCard.copy(variants = listOf(ScrydexVariant("normal", prices = prices.toList())))

  @Test
  fun aRawOnlyAnswer() {
    val card = ScrydexJson.decodeFromString<ScrydexPokemonCard>(Fixtures.englishCard)

    assertThat(card.toCardDto(ReceivedAt, nextPriceRefreshNotBefore = ReceivedAt + 24.hours).variants).containsExactly(
      VariantDto(
        name = "normal",
        rawPrices = listOf(
          RawPriceDto("NM", low = 1.11, market = 2.22, currency = "USD"),
          RawPriceDto("LP", low = null, market = 3.0, currency = "USD", isSigned = true),
        ),
        gradedPrices = null,
        pricesFetchedAt = ReceivedAt,
        nextPriceRefreshNotBefore = ReceivedAt + 24.hours,
      ),
      // The space at the end is part of the key, and a variant without prices has an empty list
      VariantDto(
        name = "inventedStampHolofoil ",
        rawPrices = emptyList(),
        gradedPrices = null,
        pricesFetchedAt = ReceivedAt,
        nextPriceRefreshNotBefore = ReceivedAt + 24.hours,
      ),
    )
  }

  /** The app reads an absent list as "not fetched", and would pay for the card each time that it is opened. */
  @Test
  fun aVariantThatLacksItsListHasNoPrices() {
    val card = ScrydexJson.decodeFromString<ScrydexPokemonCard>(
      """{"id": "zz1-9", "variants": [{"name": "normal"}, {"name": "holofoil", "prices": null}]}""",
    )

    for (variant in card.map().variants) {
      assertThat(variant.rawPrices).isEqualTo(emptyList())
      assertThat(variant.pricesFetchedAt).isEqualTo(ReceivedAt)
    }
  }

  @Test
  fun anAnswerThatWasNotAskedForPricesHasNone() {
    val card = card().toCardDto(ReceivedAt, hasPrices = false, nextPriceRefreshNotBefore = ReceivedAt + 24.hours)

    assertThat(card.variants).containsExactly(VariantDto("normal"))
  }

  @Test
  fun bothCurrenciesOfACondition() {
    val card = ScrydexJson.decodeFromString<ScrydexPokemonCard>(Fixtures.japaneseCard).map()

    assertThat(card.variants.single().rawPrices).isNotNull().containsExactly(
      RawPriceDto("NM", low = 111.0, market = 222.0, currency = "JPY"),
      RawPriceDto("NM", low = null, market = 1.11, currency = "USD"),
    )
  }

  @Test
  fun gradedRowsAreApart() {
    val trends = ScrydexPrice.Trends(days1 = ScrydexPrice.Trend(0.5, -1.5), days180 = ScrydexPrice.Trend())
    val variant = card(
      nearMint,
      graded.copy(low = 7.0, mid = 8.0, high = 9.0, isPerfect = true, isError = true, trends = trends),
    ).map().variants.single()

    assertThat(variant.rawPrices).isNotNull().containsExactly(RawPriceDto("NM", 1.5, 2.5, "USD"))
    assertThat(variant.gradedPrices).isNotNull().containsExactly(
      GradedPriceDto(
        company = "PSA",
        grade = "10",
        low = 7.0,
        mid = 8.0,
        high = 9.0,
        market = 9.5,
        currency = "USD",
        isPerfect = true,
        isError = true,
        trends = TrendsDto(days1 = TrendDto(0.5, -1.5), days180 = TrendDto()),
      ),
    )
  }

  @Test
  fun onlyAPlanWithGradedPricesHasAnEmptyListOfThem() {
    fun gradedPrices(hasGradedPrices: Boolean) =
      card(nearMint).toCardDto(ReceivedAt, hasGradedPrices = hasGradedPrices).variants.single().gradedPrices

    assertThat(gradedPrices(hasGradedPrices = true)).isEqualTo(emptyList())
    assertThat(gradedPrices(hasGradedPrices = false)).isNull()
  }

  @Test
  fun aRawRowKeepsItsTrendsAndFlags() {
    val row = nearMint.copy(
      isPerfect = true,
      isError = true,
      trends = ScrydexPrice.Trends(days7 = ScrydexPrice.Trend(1.0)),
    )

    assertThat(card(row).map().variants.single().rawPrices).isNotNull().containsExactly(
      RawPriceDto(
        "NM",
        1.5,
        2.5,
        "USD",
        isPerfect = true,
        isError = true,
        trends = TrendsDto(days7 = TrendDto(1.0)),
      ),
    )
  }

  @Test
  fun aRowWithoutAWholeKeyIsLeftOut() {
    val variant = card(
      nearMint.copy(condition = null),
      nearMint.copy(currency = null),
      graded.copy(company = null),
      graded.copy(grade = null),
      graded.copy(currency = null),
      nearMint.copy(type = "invented"),
      nearMint.copy(type = null),
    ).map().variants.single()

    assertThat(variant.rawPrices).isEqualTo(emptyList())
    assertThat(variant.gradedPrices).isNull()
  }

  @Test
  fun aVariantWithoutANameIsLeftOutAndOneKeepsItsImages() {
    val image = ScrydexImage("front", "s", "m", "l")
    val card = EnglishCard.copy(variants = listOf(ScrydexVariant(), ScrydexVariant("jumbo", images = listOf(image))))

    assertThat(card.toCardDto(ReceivedAt, hasPrices = false).variants)
      .containsExactly(VariantDto("jumbo", images = listOf(ImageDto("front", "s", "m", "l"))))
  }
}
