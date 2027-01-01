package app.deckbox.ui.pricing

import androidx.compose.runtime.Immutable
import app.deckbox.common.compose.widgets.CatalogNotice
import app.deckbox.common.compose.widgets.CatalogStatus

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

  /**
   * No Scrydex key is entered, or this build has no catalog, so nothing can be fetched. Takes precedence over the
   * others.
   */
  data object NoKey : RefreshOffer
}

/**
 * What the user can ask for while the catalog is as [CatalogStatus.blocked] says.
 *
 * @param credits what the refresh costs, or null if there is nothing to ask for
 */
fun CatalogStatus.refreshOffer(credits: Int?): RefreshOffer = when (blocked) {
  // To a price card and a value summary these are the same: nothing can be fetched, and a notice says why
  CatalogNotice.NoKey, CatalogNotice.NotInBuild -> RefreshOffer.NoKey
  CatalogNotice.LimitReached -> if (credits == null) RefreshOffer.None else RefreshOffer.LimitReached(credits)
  null -> if (credits == null) RefreshOffer.None else RefreshOffer.Offered(credits)
}
