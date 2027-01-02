package app.deckbox.core.pricing

import app.deckbox.core.cards.Card
import app.deckbox.core.cards.CardVariant
import app.deckbox.core.cards.Price
import app.deckbox.core.catalog.CatalogFreshness
import kotlin.time.Instant

/**
 * A near-mint raw market price and where it came from. Design 0004, Appendix A.
 *
 * @property variant the name of the variant it belongs to
 * @property fetchedAt when it came from Scrydex
 */
data class CardPrice(val money: Money, val variant: String, val fetchedAt: Instant)

/**
 * The currency that a card with these prices counts in: that of its own market, which is JPY for a card in Japanese and
 * USD for any other. The other of the two if no variant has a near-mint market price in it, and failing that the first
 * currency that one has. Null if no variant has a near-mint market price. Design 0004, section 4 and Appendix A.
 *
 * It is chosen for the card before a variant is, so that a card with prices in two currencies counts once.
 *
 * @param language the card's language code
 * @param prices the raw prices of each variant
 */
fun valuationCurrency(language: String, prices: List<List<Price.Raw>>): String? {
  val priced = prices.flatten().filter { it.isNearMintPrice }.map { it.currency }
  val byPreference = if (language == JAPANESE) listOf(YEN, DOLLAR) else listOf(DOLLAR, YEN)
  return byPreference.firstOrNull { it in priced } ?: priced.firstOrNull()
}

/** The [valuationCurrency] of this card at its stored prices. */
fun Card.valuationCurrency(): String? = valuationCurrency(key.language, variants.map { it.rawPrices.orEmpty() })

/**
 * The near-mint row in [currency] among these prices of one variant, or null when none has a market value. Design 0004,
 * section 4.
 *
 * Rows flagged perfect, signed or error are ignored. Rows are keyed by condition and currency (design 0002, "Prices on
 * the wire"), so at most one is expected to match; if several do, the first is used.
 *
 * @param currency from [valuationCurrency], which alone decides between the currencies of a card
 */
fun List<Price.Raw>.nearMint(currency: String): Price.Raw? =
  firstOrNull { it.isNearMintPrice && it.currency == currency }

/**
 * The price that stands for a card with these prices in lists and in sorting: the [nearMint] row of the first variant
 * that has one, in the card's [valuationCurrency]. Design 0001, section 6.
 *
 * @param language the card's language code
 * @param prices the raw prices of each variant
 */
fun headlinePrice(language: String, prices: List<List<Price.Raw>>): Price.Raw? {
  val currency = valuationCurrency(language, prices) ?: return null
  return prices.firstNotNullOfOrNull { it.nearMint(currency) }
}

/**
 * The variant's near-mint raw market price in [currency], or null when it has none or its prices were never fetched.
 * Design 0004, section 4 and Appendix A. See [nearMint] for which row counts.
 */
fun CardVariant.nearMintPrice(currency: String): CardPrice? {
  val fetchedAt = pricesFetchedAt ?: return null
  val row = rawPrices.orEmpty().nearMint(currency) ?: return null
  val market = row.market ?: return null
  return CardPrice(
    money = Money(toMinorUnits(market, currencyDecimals(row.currency)), row.currency),
    variant = name,
    fetchedAt = fetchedAt,
  )
}

/**
 * The lowest [nearMintPrice] across the card's variants in its [valuationCurrency], or null when no variant has one.
 * Design 0004, section 4 and Appendix A.
 *
 * The earlier variant wins a tie.
 */
fun Card.cheapestPrice(): CardPrice? {
  val currency = valuationCurrency() ?: return null
  return variants
    .mapNotNull { it.nearMintPrice(currency) }
    .minByOrNull { it.money.minorUnits }
}

/**
 * Whether a price fetched at [fetchedAt] is more than 48 hours old at [now]. Design 0002, "Age label".
 *
 * A fetch time after [now], from a device clock that is behind, is not stale.
 */
fun isStale(fetchedAt: Instant, now: Instant): Boolean = now - fetchedAt > CatalogFreshness.PriceAgeLabel

private const val NEAR_MINT = "NM"
private const val JAPANESE = "ja"
private const val YEN = "JPY"
private const val DOLLAR = "USD"

private val Price.Raw.isNearMintPrice: Boolean get() = condition == NEAR_MINT && !isFlagged && market != null

/** Whether it is the price of a perfect, signed or error card, which the app does not show. Design 0004, section 2. */
val Price.isFlagged: Boolean get() = isPerfect || isSigned || isError
