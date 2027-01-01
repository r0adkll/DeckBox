package app.deckbox.ui.pricing

import androidx.compose.runtime.Immutable
import app.deckbox.core.pricing.Valuation

/**
 * What a [ValueSummary] shows. Design 0004, Appendices A and B.
 *
 * @property valuation what the stored prices give, or null when none are stored. One with cards that are not loaded, and
 * no others but those reported missing, means the same
 * @property refresh how the last refresh went
 */
@Immutable
data class ValueState(
  val valuation: Valuation?,
  val refresh: RefreshState = RefreshState.Idle,
  val offer: RefreshOffer = RefreshOffer.None,
) {
  internal val storedValuation: Valuation?
    get() = valuation?.takeUnless { it.notLoadedCards > 0 && it.hasNoneStored }

  /** With no key this is where "Connect Scrydex" goes, also when the only cards were reported missing. */
  internal val isNothingStored: Boolean
    get() = valuation == null || (valuation.notLoadedCards + valuation.missingCards > 0 && valuation.hasNoneStored)

  /** A refresh that is running was sent before the limit was reached, so it still brings prices. */
  internal val isBlocked: Boolean
    get() = when (offer) {
      RefreshOffer.NoKey -> true
      is RefreshOffer.LimitReached -> refresh != RefreshState.Running
      RefreshOffer.None, is RefreshOffer.Offered -> false
    }

  private val Valuation.hasNoneStored: Boolean get() = pricedCards + unpricedCards == 0
}

enum class RefreshState { Idle, Running, Failed }
