package app.deckbox.core.pricing

import app.deckbox.core.cards.Card
import app.deckbox.core.cards.CardAttributes
import app.deckbox.core.cards.CardKey
import app.deckbox.core.cards.Stacked
import kotlin.time.Instant

/**
 * What a deck or booster pack is worth at each card's [cheapestPrice]. Design 0004, section 4 and Appendix A.
 *
 * Every count is of copies, not of distinct cards.
 *
 * @property subtotals one per currency: USD, JPY, then by code. Never added together.
 * @property pricedCards copies that [subtotals] include
 * @property unpricedCards copies whose prices were fetched and hold no near-mint market value
 * @property notLoadedCards copies with no price, and either a variant whose prices were never fetched or
 * [CardAttributes.Unreadable] attributes and no variants. Without [missingCards]
 * @property missingCards copies that would be not loaded, of a card that the catalog reported missing
 * @property stalePrices copies priced from a fetch that [isStale]
 * @property oldestPriceAt the earliest fetch among the priced copies, stale or not; null when there are none
 */
data class Valuation(
  val subtotals: List<Subtotal>,
  val pricedCards: Int,
  val unpricedCards: Int,
  val notLoadedCards: Int,
  val missingCards: Int,
  val stalePrices: Int,
  val oldestPriceAt: Instant?,
)

/**
 * The part of a [Valuation] in one currency.
 *
 * @property cards copies included in [money]
 */
data class Subtotal(val money: Money, val cards: Int)

/**
 * Values these counted cards at [now]. Pass the cards of every board, since all of them count. Design 0004, section 4.
 *
 * An entry with no copies adds nothing.
 *
 * @param missing the cards that the catalog reported missing. Design 0004, amendment 3
 */
fun Iterable<Stacked<Card>>.valuation(now: Instant, missing: Set<CardKey> = emptySet()): Valuation {
  val priced = mutableListOf<PricedCopies>()
  var unpricedCards = 0
  var notLoadedCards = 0
  var missingCards = 0
  for ((card, count) in this) {
    if (count <= 0) continue
    val price = card.cheapestPrice()
    when {
      price != null -> priced += PricedCopies(price, count)
      card.isNotLoaded() -> if (card.key in missing) missingCards += count else notLoadedCards += count
      else -> unpricedCards += count
    }
  }
  return Valuation(
    subtotals = priced
      .groupBy { it.price.money.currency }
      .map { (currency, copies) ->
        Subtotal(
          money = Money(copies.sumOf { it.price.money.minorUnits * it.count }, currency),
          cards = copies.sumOf { it.count },
        )
      }
      .sortedWith(compareBy({ currencyRank(it.money.currency) }, { it.money.currency })),
    pricedCards = priced.sumOf { it.count },
    unpricedCards = unpricedCards,
    notLoadedCards = notLoadedCards,
    missingCards = missingCards,
    stalePrices = priced.filter { isStale(it.price.fetchedAt, now) }.sumOf { it.count },
    oldestPriceAt = priced.minOfOrNull { it.price.fetchedAt },
  )
}

private class PricedCopies(val price: CardPrice, val count: Int)

/** Whether a card that has no [cheapestPrice] counts as not loaded rather than unpriced. Design 0004, Appendix A. */
private fun Card.isNotLoaded(): Boolean =
  variants.any { it.rawPrices == null } || (attributes == CardAttributes.Unreadable && variants.isEmpty())

private fun currencyRank(code: String): Int = when (code) {
  "USD" -> 0
  "JPY" -> 1
  else -> 2
}
