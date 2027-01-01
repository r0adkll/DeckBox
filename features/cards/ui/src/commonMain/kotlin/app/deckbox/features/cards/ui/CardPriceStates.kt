package app.deckbox.features.cards.ui

import app.deckbox.core.cards.CardAttributes
import app.deckbox.core.cards.CardVariant
import app.deckbox.core.cards.Price
import app.deckbox.core.coroutines.LoadState
import app.deckbox.core.pricing.Money
import app.deckbox.core.pricing.currencyDecimals
import app.deckbox.core.pricing.isFlagged
import app.deckbox.core.pricing.isStale
import app.deckbox.core.pricing.nearMintPrice
import app.deckbox.core.pricing.toMinorUnits
import app.deckbox.ui.pricing.RawRow
import app.deckbox.ui.pricing.VariantOption
import app.deckbox.ui.pricing.VariantPrices
import kotlin.time.Instant
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

/** The one that was [picked], or else the first with a near-mint price, or else the first. Design 0004, section 2. */
internal fun selectedVariant(variants: List<CardVariant>, picked: String?): CardVariant? =
  variants.find { it.name == picked }
    ?: variants.firstOrNull { it.nearMintPrice() != null }
    ?: variants.firstOrNull()

internal fun List<CardVariant>.toOptions(): ImmutableList<VariantOption> =
  map { VariantOption(it.name, hasPrices = it.rawRows().isNotEmpty()) }.toImmutableList()

/** The stored prices of [variant], or null when they were never fetched. */
internal fun KnownCard.pricesOf(variant: CardVariant?, now: Instant): LoadState<VariantPrices>? {
  if (variant == null) {
    // A card without variants has no prices, and that is as old as the card
    val checkedAt = stored?.takeUnless { it.card.attributes == CardAttributes.Unreadable }?.details?.fetchedAt
    return checkedAt?.let { LoadState.Loaded(VariantPrices(it, isStale(it, now), nearMint = null, persistentListOf())) }
  }
  val checkedAt = variant.pricesFetchedAt ?: return null
  return LoadState.Loaded(
    VariantPrices(
      checkedAt = checkedAt,
      stale = isStale(checkedAt, now),
      nearMint = variant.nearMintPrice()?.money,
      rows = variant.rawRows().toImmutableList(),
    ),
  )
}

/** One row for each condition that has a number, without signed, perfect or error cards. */
private fun CardVariant.rawRows(): List<RawRow> = rawPrices.orEmpty()
  .filter { !it.isFlagged && (it.market != null || it.low != null) }
  .map { RawRow(it.condition, market = it.money(it.market), low = it.money(it.low)) }

private fun Price.money(amount: Double?): Money? =
  amount?.let { Money(toMinorUnits(it, currencyDecimals(currency)), currency) }
