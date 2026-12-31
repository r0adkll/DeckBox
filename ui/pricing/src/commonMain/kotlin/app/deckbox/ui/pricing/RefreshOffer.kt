package app.deckbox.ui.pricing

import androidx.compose.runtime.Immutable

/**
 * Whether the user can ask for newer prices. Everything but [None] is for desktop direct mode only, where a request
 * costs the user Scrydex credits. Design 0004, section 3 and Appendix B.
 */
@Immutable
sealed interface RefreshOffer {
  /** There is nothing to refresh, or the app does it by itself. */
  data object None : RefreshOffer

  data class Offered(val credits: Int) : RefreshOffer

  /** Today's credit limit does not allow it. */
  data class LimitReached(val credits: Int) : RefreshOffer

  /** No Scrydex key is entered, so nothing can be fetched. Takes precedence over the others. */
  data object NoKey : RefreshOffer
}
