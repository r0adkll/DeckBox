package app.deckbox.ui.pricing

import androidx.compose.runtime.Immutable
import app.deckbox.core.coroutines.LoadState
import app.deckbox.core.pricing.Money
import kotlin.time.Instant
import kotlinx.collections.immutable.ImmutableList

/**
 * What a [PriceCard] shows. Design 0004, section 2 and Appendix A.
 *
 * @property variants all of the card's, in the order they arrive
 * @property selectedVariant the name of one of [variants]
 * @property prices the selected variant's. [LoadState.Loading] while a fetch runs for prices that are not stored, and
 * [LoadState.Error] when it failed. A failed refresh of stored prices stays [LoadState.Loaded]
 * @property isRefreshing whether the refresh of [prices] that the user asked for is running. One that the app starts by
 * itself is not shown
 * @property isMissing whether [prices] are [LoadState.Error] because the catalog reported the card missing, and not
 * because a fetch failed
 * @property isNotAskedFor whether [prices] are [LoadState.Error] because nothing has asked for them yet: in direct mode
 * that can wait for the user
 */
@Immutable
data class PriceCardState(
  val variants: ImmutableList<VariantOption>,
  val selectedVariant: String,
  val prices: LoadState<out VariantPrices>,
  val refresh: RefreshOffer = RefreshOffer.None,
  val isRefreshing: Boolean = false,
  val isMissing: Boolean = false,
  val isNotAskedFor: Boolean = false,
) {
  internal val hasStoredPrices: Boolean get() = prices is LoadState.Loaded || variants.any { it.hasPrices }

  /** Whether the card's notice of why nothing can be fetched takes its place. */
  val saysWhyBlocked: Boolean get() = refresh == RefreshOffer.NoKey && !hasStoredPrices
}

/**
 * A variant to choose in a [PriceCard], which draws its [variantLabel].
 *
 * @property hasPrices whether any raw price of it is stored
 */
@Immutable
data class VariantOption(val name: String, val hasPrices: Boolean)

/**
 * The stored raw prices of one variant.
 *
 * @property checkedAt the variant's `pricesFetchedAt`
 * @property stale whether that [isStale][app.deckbox.core.pricing.isStale]
 * @property nearMint the near-mint market price, or null when there is none. Of prices in two currencies, the one that
 * the card counts in
 * @property rows one per condition and currency that has data, without flagged rows. The conditions are in any order,
 * and the rows of one condition in the order they are shown: the currency of [nearMint] first. Empty when the prices
 * were fetched and there are none
 */
@Immutable
data class VariantPrices(
  val checkedAt: Instant,
  val stale: Boolean,
  val nearMint: Money?,
  val rows: ImmutableList<RawRow>,
)

/** @property condition a code such as `NM`, as delivered */
@Immutable
data class RawRow(val condition: String, val market: Money?, val low: Money?)
