package app.deckbox.features.cards.api.catalog

import app.deckbox.core.cards.Card
import app.deckbox.core.catalog.Freshness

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
  /** Whether the prices of every variant were fetched, even if there turned out to be none. */
  val hasAllPrices: Boolean get() = card.variants.none { it.rawPrices == null }
}
