package app.deckbox.backend.scrydex

import kotlin.time.Instant

/**
 * A successful answer.
 *
 * @property answeredAt the time in the server's `Date` header, which is the time of any prices in [value]. Null if the
 * header is missing or cannot be read.
 */
data class ScrydexResponse<out T>(
  val value: T,
  val credits: ScrydexCredits,
  val answeredAt: Instant?,
)

/**
 * What an answer says about credits. Each is null if its header is missing, as on a `401` and on the usage endpoint,
 * which are free. Design 0002, "Direct mode" and "Credit ledger" (amendment 7, A3 and A8).
 *
 * @property cost what the request cost, `x-credits-cost`
 * @property remaining what is left of the plan's credits after it, `x-credits-remaining`
 */
data class ScrydexCredits(
  val cost: Int?,
  val remaining: Int?,
)

/**
 * One page of a list.
 *
 * @property page counted from 1
 * @property count how many items Scrydex says this page has
 * @property totalCount how many items all pages have
 * @property unreadable the ids of items that Scrydex sent and that are missing from [items] because they could not be
 * read. An id is null if that could not be read either. Scrydex does have these cards, so they are not missing ones.
 */
data class ScrydexPage<out T>(
  val items: List<T>,
  val page: Int,
  val pageSize: Int,
  val count: Int,
  val totalCount: Int,
  val unreadable: List<String?> = emptyList(),
) {
  /** Null on the last page, because a page past the end costs a credit. */
  val nextPage: Int?
    get() = (page + 1).takeIf { items.isNotEmpty() && page.toLong() * pageSize < totalCount }
}
