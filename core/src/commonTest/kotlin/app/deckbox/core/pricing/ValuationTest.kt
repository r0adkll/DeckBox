package app.deckbox.core.pricing

import app.deckbox.core.cards.Card
import app.deckbox.core.cards.Stacked
import app.deckbox.core.cards.stack
import assertk.assertThat
import assertk.assertions.isEqualTo
import kotlin.test.Test
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.milliseconds

class ValuationTest {

  private val now = FetchedAt + 1.hours

  private val empty = Valuation(
    subtotals = emptyList(),
    pricedCards = 0,
    unpricedCards = 0,
    notLoadedCards = 0,
    missingCards = 0,
    stalePrices = 0,
    oldestPriceAt = null,
  )

  @Test
  fun `no cards have no value`() {
    assertThat(emptyList<Stacked<Card>>().valuation(now)).isEqualTo(empty)
  }

  @Test
  fun `one card is counted as priced then not loaded then unpriced`() {
    val price = raw(5.0)
    val priced = empty.copy(
      subtotals = listOf(Subtotal(Money(1_500, "USD"), 3)),
      pricedCards = 3,
      oldestPriceAt = FetchedAt,
    )
    val notLoaded = empty.copy(notLoadedCards = 3)
    val unpriced = empty.copy(unpricedCards = 3)
    val cases = listOf(
      Triple("priced", card(fetched("a", price)), priced),
      Triple("priced with a variant never fetched", card(neverFetched("a"), fetched("b", price)), priced),
      Triple("priced with a variant that has none", card(fetched("a"), fetched("b", price)), priced),
      Triple("never fetched", card(neverFetched("a"), neverFetched("b")), notLoaded),
      Triple("none and never fetched", card(fetched("a"), neverFetched("b")), notLoaded),
      Triple("no market and never fetched", card(fetched("a", raw(null)), neverFetched("b")), notLoaded),
      Triple("fetched and empty", card(fetched("a"), fetched("b")), unpriced),
      Triple("no market value", card(fetched("a", raw(null, low = 1.0))), unpriced),
      Triple("no near-mint row", card(fetched("a", raw(4.0, "LP"))), unpriced),
      Triple("only flagged", card(fetched("a", raw(4.0).copy(isSigned = true))), unpriced),
      Triple("graded and no raw", card(fetched("a").copy(gradedPrices = listOf(graded(500.0)))), unpriced),
      Triple("no variants", card(), unpriced),
      Triple("unreadable with no variants", unreadableCard(), notLoaded),
      Triple("unreadable and priced", unreadableCard(fetched("a", price)), priced),
      Triple("unreadable and never fetched", unreadableCard(neverFetched("a")), notLoaded),
      Triple("unreadable, fetched and empty", unreadableCard(fetched("a")), unpriced),
    )
    for ((name, card, expected) in cases) {
      assertThat(listOf(card.stack(3)).valuation(now), name).isEqualTo(expected)
    }
  }

  @Test
  fun `only a card without prices counts as missing when it was reported so`() {
    val price = raw(5.0)
    val cases = listOf(
      Triple("never fetched", card(neverFetched("a")), empty.copy(missingCards = 3)),
      Triple("unreadable with no variants", unreadableCard(), empty.copy(missingCards = 3)),
      Triple("fetched and empty", card(fetched("a")), empty.copy(unpricedCards = 3)),
      Triple(
        "priced",
        card(fetched("a", price)),
        empty.copy(
          subtotals = listOf(Subtotal(Money(1_500, "USD"), 3)),
          pricedCards = 3,
          oldestPriceAt = FetchedAt,
        ),
      ),
    )
    for ((name, card, expected) in cases) {
      assertThat(listOf(card.stack(3)).valuation(now, missing = setOf(card.key)), name).isEqualTo(expected)
    }
  }

  @Test
  fun `a mixed deck reports every group in copies`() {
    val old = now - 8.days
    val older = now - 9.days
    val deck = listOf(
      pricedCard(1.25).stack(4),
      pricedCard(300.0, "JPY", at = old).stack(3),
      pricedCard(10.0, at = older).stack(2),
      card(neverFetched("a")).stack(7),
      card(fetched("a")).stack(11),
      unreadableCard().stack(13),
      card().stack(17),
    )
    assertThat(deck.valuation(now)).isEqualTo(
      Valuation(
        subtotals = listOf(Subtotal(Money(2_500, "USD"), 6), Subtotal(Money(900, "JPY"), 3)),
        pricedCards = 9,
        unpricedCards = 28,
        notLoadedCards = 20,
        missingCards = 0,
        stalePrices = 5,
        oldestPriceAt = older,
      ),
    )
  }

  @Test
  fun `English and Japanese cards with prices in both currencies give two subtotals`() {
    val both = card(fetched("normal", raw(300.0, currency = "JPY"), raw(2.0)))
    val dollarsOnly = card(fetched("normal", raw(0.5)))
    val deck = listOf(both.stack(3), both.inEnglish().stack(4), dollarsOnly.stack(2))
    val value = deck.valuation(now)
    assertThat(value.subtotals)
      .isEqualTo(listOf(Subtotal(Money(900, "USD"), 6), Subtotal(Money(900, "JPY"), 3)))
    assertThat(value.pricedCards, "no card counts twice").isEqualTo(9)
  }

  @Test
  fun `each card counts at its cheapest variant`() {
    val card = card(fetched("dear", raw(20.0)), fetched("cheap", raw(3.0)))
    assertThat(listOf(card.stack(2)).valuation(now).subtotals)
      .isEqualTo(listOf(Subtotal(Money(600, "USD"), 2)))
  }

  @Test
  fun `the age is that of the variant that was counted`() {
    val card = card(fetched("dear", raw(20.0), at = now - 30.days), fetched("cheap", raw(3.0), at = now))
    val value = listOf(card.stack()).valuation(now)
    assertThat(value.stalePrices).isEqualTo(0)
    assertThat(value.oldestPriceAt).isEqualTo(now)
  }

  @Test
  fun `subtotals are dollars then yen then by code whatever the deck order`() {
    val deck = listOf("GBP", "JPY", "EUR", "AUD", "USD").map { pricedCard(1.0, it).stack() }
    val expected = listOf("USD", "JPY", "AUD", "EUR", "GBP")
    for (cards in listOf(deck, deck.reversed())) {
      assertThat(cards.valuation(now).subtotals.map { it.money.currency }).isEqualTo(expected)
    }
  }

  @Test
  fun `each price is rounded once and then multiplied`() {
    // Multiplying first would give 402 cents, and adding before rounding 804.
    val card = pricedCard(1.005)
    val deck = listOf(card.stack(4), card.stack(4))
    assertThat(deck.valuation(now).subtotals).isEqualTo(listOf(Subtotal(Money(808, "USD"), 8)))
  }

  @Test
  fun `a price of zero is priced`() {
    val value = listOf(pricedCard(0.0).stack(2)).valuation(now)
    assertThat(value).isEqualTo(
      empty.copy(subtotals = listOf(Subtotal(Money(0, "USD"), 2)), pricedCards = 2, oldestPriceAt = FetchedAt),
    )
  }

  @Test
  fun `large totals do not overflow an Int or lose cents`() {
    // 9 * 10^16 minor units and more, past the integers a Double holds exactly.
    val deck = listOf(pricedCard(999_999_999.99).stack(1_000_000), pricedCard(0.01).stack(1))
    assertThat(deck.valuation(now).subtotals)
      .isEqualTo(listOf(Subtotal(Money(99_999_999_999_000_001, "USD"), 1_000_001)))
  }

  @Test
  fun `an entry with no copies adds nothing`() {
    val deck = listOf(
      pricedCard(5.0, at = now - 30.days).stack(0),
      card(neverFetched("a")).stack(0),
      card().stack(0),
    )
    assertThat(deck.valuation(now)).isEqualTo(empty)
  }

  @Test
  fun `prices are stale from just past 48 hours`() {
    val cases = listOf(
      48.hours to 0,
      48.hours + 1.milliseconds to 2,
      // The device clock is behind the fetch time.
      (-3).days to 0,
    )
    for ((age, stale) in cases) {
      val value = listOf(pricedCard(1.0).stack(2)).valuation(FetchedAt + age)
      assertThat(value.stalePrices, "$age old").isEqualTo(stale)
      assertThat(value.oldestPriceAt, "$age old").isEqualTo(FetchedAt)
    }
  }
}
