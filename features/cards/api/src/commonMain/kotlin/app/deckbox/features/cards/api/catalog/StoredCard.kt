package app.deckbox.features.cards.api.catalog

import app.deckbox.core.cards.Card
import app.deckbox.core.catalog.Freshness
import kotlin.time.Instant

/**
 * A card from the catalog database, and how old its parts are.
 *
 * @property details of everything but the prices
 * @property prices of the variants whose prices were fetched: the oldest fetch, and when the first of them goes stale.
 * Null when there are none. See [hasAllPrices].
 */
data class StoredCard(
  val card: Card,
  val details: Freshness,
  val prices: Freshness?,
) {
  /**
   * Whether the prices of every variant were fetched, even if there turned out to be none.
   *
   * This relies on [CatalogApi][app.deckbox.network.catalog.CatalogApi] answering with an empty list for a variant that
   * has no prices. Leaving the list out means it was not fetched, and the card would be requested each time it is opened.
   */
  val hasAllPrices: Boolean get() = card.variants.none { it.rawPrices == null }

  /** Whether at [now] some of the prices were never fetched, or are stale. */
  fun wantsPrices(now: Instant): Boolean = !hasAllPrices || prices?.isStale(now) == true
}
