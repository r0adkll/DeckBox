package app.deckbox.core.pricing

import app.deckbox.core.cards.Price
import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isNull
import kotlin.test.Test
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes

class CardPriceTest {

  // Near-mint price of a variant

  @Test
  fun `the near-mint price is the market value with its variant and fetch time`() {
    val variant = fetched("holofoil", raw(4.0, "LP"), raw(12.345, "NM", low = 9.0), raw(1.0, "DM"))
    assertThat(variant.nearMintPrice("USD")).isEqualTo(CardPrice(Money(1_235, "USD"), "holofoil", FetchedAt))
  }

  @Test
  fun `the currency sets the decimals`() {
    val variant = fetched("holofoil", raw(12_800.0, currency = "JPY"))
    assertThat(variant.nearMintPrice("JPY")?.money).isEqualTo(Money(12_800, "JPY"))
  }

  @Test
  fun `only a near-mint row in the currency asked for counts`() {
    val rows = listOf(raw(50.0, currency = "JPY"), raw(0.5))
    for (variant in listOf(fetched("v", *rows.toTypedArray()), fetched("v", *rows.reversed().toTypedArray()))) {
      assertThat(variant.nearMintPrice("JPY")?.money).isEqualTo(Money(50, "JPY"))
      assertThat(variant.nearMintPrice("USD")?.money).isEqualTo(Money(50, "USD"))
      assertThat(variant.nearMintPrice("EUR")).isNull()
    }
  }

  @Test
  fun `a variant without a usable near-mint row has no price`() {
    val cases = mapOf(
      "never fetched" to neverFetched("v"),
      "fetched and empty" to fetched("v"),
      "no near-mint row" to fetched("v", raw(4.0, "LP"), raw(3.0, "MP")),
      "low but no market" to fetched("v", raw(null, low = 5.0)),
      "perfect" to fetched("v", raw(5.0).copy(isPerfect = true)),
      "signed" to fetched("v", raw(5.0).copy(isSigned = true)),
      "error" to fetched("v", raw(5.0).copy(isError = true)),
      "graded only and no raw" to fetched("v").copy(gradedPrices = listOf(graded(500.0))),
    )
    for ((name, variant) in cases) {
      assertThat(variant.nearMintPrice("USD"), name).isNull()
    }
  }

  @Test
  fun `rows that do not count are skipped to reach one that does`() {
    val variant = fetched("v", raw(1.0).copy(isSigned = true), raw(null), raw(7.0))
    assertThat(variant.nearMintPrice("USD")?.money).isEqualTo(Money(700, "USD"))
  }

  @Test
  fun `a market value of zero is a price`() {
    assertThat(fetched("v", raw(0.0)).nearMintPrice("USD")?.money).isEqualTo(Money(0, "USD"))
  }

  // The currency a card counts in

  @Test
  fun `a card counts in the currency of its own market and failing that in the other`() {
    val yen = raw(50.0, currency = "JPY")
    val dollars = raw(0.5)
    val euros = raw(0.4, currency = "EUR")
    val cases = listOf(
      // Name, the rows of each variant, in Japanese, in English
      Case("both", listOf(listOf(yen, dollars)), "JPY", "USD"),
      Case("both, dollars first", listOf(listOf(dollars, yen)), "JPY", "USD"),
      Case("on two variants", listOf(listOf(yen), listOf(dollars)), "JPY", "USD"),
      Case("on two variants, dollars first", listOf(listOf(dollars), listOf(yen)), "JPY", "USD"),
      Case("dollars only", listOf(emptyList(), listOf(dollars)), "USD", "USD"),
      Case("yen only", listOf(listOf(yen)), "JPY", "JPY"),
      Case("a third before both", listOf(listOf(euros, dollars, yen)), "JPY", "USD"),
      Case("a third before the other", listOf(listOf(euros), listOf(dollars)), "USD", "USD"),
      Case("a third only", listOf(listOf(euros)), "EUR", "EUR"),
      Case("no variants", emptyList(), null, null),
      Case("no rows", listOf(emptyList(), emptyList()), null, null),
    )
    for ((name, prices, inJapanese, inEnglish) in cases) {
      assertThat(valuationCurrency("ja", prices), "$name, in Japanese").isEqualTo(inJapanese)
      assertThat(valuationCurrency("en", prices), "$name, in English").isEqualTo(inEnglish)
    }
  }

  @Test
  fun `rows that do not count do not choose the currency`() {
    val yen = raw(50.0, currency = "JPY")
    val cases = mapOf(
      "played" to yen.copy(condition = "LP"),
      "no market" to yen.copy(market = null, low = 50.0),
      "signed" to yen.copy(isSigned = true),
    )
    for ((name, row) in cases) {
      assertThat(valuationCurrency("ja", listOf(listOf(row, raw(0.5)))), name).isEqualTo("USD")
      assertThat(valuationCurrency("ja", listOf(listOf(row))), name).isNull()
    }
  }

  @Test
  fun `the headline price is the first variant's in the currency of the card`() {
    val prices = listOf(
      listOf(raw(7.0)),
      listOf(raw(6.0), raw(900.0, currency = "JPY")),
      listOf(raw(800.0, currency = "JPY")),
    )
    assertThat(headlinePrice("ja", prices)).isEqualTo(raw(900.0, currency = "JPY"))
    assertThat(headlinePrice("en", prices)).isEqualTo(raw(7.0))
    assertThat(headlinePrice("ja", listOf(listOf(raw(1.0, "LP"))))).isNull()
  }

  // Cheapest price of a card

  @Test
  fun `the cheapest variant wins wherever it is`() {
    val low = fetched("low", raw(2.0))
    val mid = fetched("mid", raw(10.0))
    val high = fetched("high", raw(30.0))
    for (card in listOf(card(low, mid, high), card(high, low, mid), card(mid, high, low))) {
      assertThat(card.cheapestPrice()?.variant).isEqualTo("low")
    }
  }

  @Test
  fun `the cheapest price keeps its own fetch time`() {
    val later = FetchedAt + 1.hours
    val card = card(fetched("first", raw(3.0)), fetched("second", raw(2.0), at = later))
    assertThat(card.cheapestPrice()).isEqualTo(CardPrice(Money(200, "USD"), "second", later))
  }

  @Test
  fun `a tie goes to the earlier variant`() {
    val a = fetched("a", raw(2.0))
    val b = fetched("b", raw(2.0))
    val dear = fetched("dear", raw(9.0))
    assertThat(card(dear, a, b).cheapestPrice()?.variant).isEqualTo("a")
    assertThat(card(dear, b, a).cheapestPrice()?.variant).isEqualTo("b")
  }

  @Test
  fun `prices that round to the same cent are a tie`() {
    val card = card(fetched("first", raw(2.004)), fetched("second", raw(2.001)))
    assertThat(card.cheapestPrice()?.variant).isEqualTo("first")
  }

  @Test
  fun `cheaper prices that do not count are ignored`() {
    val card = card(
      neverFetched("not fetched"),
      fetched("none"),
      fetched("flagged", raw(0.5).copy(isError = true)),
      fetched("no market", raw(null, low = 0.25)),
      fetched("played", raw(0.75, "LP")),
      fetched("graded", raw(8.0)).copy(gradedPrices = listOf(graded(0.1))),
      fetched("plain", raw(6.0)),
    )
    assertThat(card.cheapestPrice()?.variant).isEqualTo("plain")
  }

  @Test
  fun `only prices in the currency of the card are compared`() {
    val yen = fetched("yen", raw(900.0, currency = "JPY"), raw(1.0))
    val dollars = fetched("dollars", raw(5.0))
    val fewerYen = fetched("fewer yen", raw(9.0), raw(800.0, currency = "JPY"))
    for (variants in listOf(listOf(yen, dollars, fewerYen), listOf(dollars, fewerYen, yen))) {
      val japanese = card(*variants.toTypedArray())
      assertThat(japanese.cheapestPrice()).isEqualTo(CardPrice(Money(800, "JPY"), "fewer yen", FetchedAt))
      assertThat(japanese.inEnglish().cheapestPrice()).isEqualTo(CardPrice(Money(100, "USD"), "yen", FetchedAt))
    }
  }

  @Test
  fun `a Japanese card with dollars only counts in dollars`() {
    val card = card(fetched("dear", raw(5.0)), fetched("cheap", raw(2.0), raw(300.0, "LP", currency = "JPY")))
    assertThat(card.cheapestPrice()?.money).isEqualTo(Money(200, "USD"))
  }

  @Test
  fun `a card with no price at all has no cheapest price`() {
    assertThat(card().cheapestPrice()).isNull()
    assertThat(card(neverFetched("a"), fetched("b")).cheapestPrice()).isNull()
  }

  // Staleness

  @Test
  fun `a price is stale only when it is more than 48 hours old`() {
    val cases = listOf(
      Duration.ZERO to false,
      24.hours to false,
      48.hours - 1.milliseconds to false,
      48.hours to false,
      48.hours + 1.milliseconds to true,
      8.days to true,
      // The device clock is behind the fetch time.
      (-1).minutes to false,
      (-30).days to false,
    )
    for ((age, stale) in cases) {
      assertThat(isStale(fetchedAt = FetchedAt, now = FetchedAt + age), "$age old").isEqualTo(stale)
    }
  }

  private data class Case(
    val name: String,
    val prices: List<List<Price.Raw>>,
    val inJapanese: String?,
    val inEnglish: String?,
  )
}
