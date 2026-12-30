package app.deckbox.backend.contract

import kotlinx.serialization.Serializable

/**
 * One page of a paged route. Design 0002, "Wire types" and Appendix F.
 *
 * @property pageSize 100 on every paged route
 * @property count how many [items] this page has; a page past the end is empty
 * @property totalCount how many items all pages have
 * @property nextPage null on the last page
 */
@Serializable
data class PageDto<T>(
  val items: List<T>,
  val page: Int,
  val pageSize: Int,
  val count: Int,
  val totalCount: Int,
  val nextPage: Int?,
)
