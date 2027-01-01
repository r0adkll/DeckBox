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
 * The near-mint row among these prices of one variant, or null when none has a market value. Design 0004, section 4.
 *
 * Rows flagged perfect, signed or error are ignored. Rows are keyed by condition (design 0002, "Prices on the wire"),
 * so at most one is expected to match; if several do, the first is used.
 */
fun List<Price.Raw>.nearMint(): Price.Raw? =
  firstOrNull { it.condition == NEAR_MINT && !it.isFlagged && it.market != null }

/**
 * The variant's near-mint raw market price, or null when it has none or its prices were never fetched. Design 0004,
 * section 4 and Appendix A. See [nearMint] for which row counts.
 */
fun CardVariant.nearMintPrice(): CardPrice? {
  val fetchedAt = pricesFetchedAt ?: return null
  val row = rawPrices.orEmpty().nearMint() ?: return null
  val market = row.market ?: return null
  return CardPrice(
    money = Money(toMinorUnits(market, currencyDecimals(row.currency)), row.currency),
    variant = name,
    fetchedAt = fetchedAt,
  )
}

/**
 * The lowest [nearMintPrice] across the card's variants, or null when no variant has one. Design 0004, section 4 and
 * Appendix A.
 *
 * The earlier variant wins a tie. Only prices in the currency of the first priced variant are compared.
 */
fun Card.cheapestPrice(): CardPrice? {
  val prices = variants.mapNotNull { it.nearMintPrice() }
  val currency = prices.firstOrNull()?.money?.currency
  return prices
    .filter { it.money.currency == currency }
    .minByOrNull { it.money.minorUnits }
}

/**
 * Whether a price fetched at [fetchedAt] is more than 48 hours old at [now]. Design 0002, "Age label".
 *
 * A fetch time after [now], from a device clock that is behind, is not stale.
 */
fun isStale(fetchedAt: Instant, now: Instant): Boolean = now - fetchedAt > CatalogFreshness.PriceAgeLabel

private const val NEAR_MINT = "NM"

/** Whether it is the price of a perfect, signed or error card, which the app does not show. Design 0004, section 2. */
val Price.isFlagged: Boolean get() = isPerfect || isSigned || isError
