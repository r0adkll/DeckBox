package app.deckbox.ui.pricing

import androidx.compose.runtime.Immutable
import app.deckbox.core.pricing.Valuation

/**
 * What a [ValueSummary] shows. Design 0004, Appendices A and B.
 *
 * @property valuation what the stored prices give, or null when none are stored. One in which every card is not loaded
 * means the same
 * @property refresh how the last refresh went
 */
@Immutable
data class ValueState(
  val valuation: Valuation?,
  val refresh: RefreshState = RefreshState.Idle,
  val offer: RefreshOffer = RefreshOffer.None,
) {
  internal val storedValuation: Valuation?
    get() = valuation?.takeUnless { it.notLoadedCards > 0 && it.pricedCards + it.unpricedCards == 0 }
}

enum class RefreshState { Idle, Running, Failed }
