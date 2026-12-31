package app.deckbox.core.catalog

import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant

/**
 * How the app reaches the catalog, bound by the app graph. Design 0002, "Direct mode".
 *
 * In both modes, what is not stored is fetched when it is opened. They differ in what happens to stale stored data.
 */
enum class CatalogMode {
  /** Through the backend. Stale data is fetched again when it is opened, behind the stored values. */
  Backend,

  /**
   * From Scrydex, with the user's own credits. Stored data is never fetched again unless the user asks, however old
   * it is.
   */
  Direct,
  ;

  /** Whether opening data of this [freshness] at [now] fetches it again without being asked. */
  fun refetches(freshness: Freshness, now: Instant): Boolean = this == Backend && freshness.isStale(now)
}

/**
 * The freshness table of design 0002, "App-facing API". The only place that states these numbers.
 *
 * In [CatalogMode.Direct] a window decides when a refresh is offered, not when one is sent.
 */
object CatalogFreshness {

  /** From a variant's `pricesFetchedAt`. In backend mode also not before its `nextPriceRefreshNotBefore`. */
  val Prices: Duration = 24.hours

  /** From when the app fetched the list. */
  val ExpansionList: Duration = 24.hours

  /** From when the app fetched the page. */
  val SearchResults: Duration = 24.hours

  /** A price older than this gets an age label. It does not decide when to refresh. */
  val PriceAgeLabel: Duration = 48.hours

  /** Expansion card pages, and what a card says apart from its prices. From when the app fetched them. */
  fun cardDetails(mode: CatalogMode): Duration = when (mode) {
    CatalogMode.Backend -> 7.days
    CatalogMode.Direct -> 30.days
  }
}

/**
 * How old stored data is. A screen shows [fetchedAt], and offers a refresh when [isStale].
 *
 * @property staleAt the end of the data's freshness window
 */
data class Freshness(val fetchedAt: Instant, val staleAt: Instant) {

  constructor(fetchedAt: Instant, window: Duration) : this(fetchedAt, fetchedAt + window)

  fun isStale(now: Instant): Boolean = now >= staleAt
}

/** A [value] from the catalog database, and how old it is. */
data class Stored<out T>(val value: T, val freshness: Freshness)
