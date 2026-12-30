package app.deckbox.network

data class PagedResponse<Data>(
  val data: List<Data>,
  val page: Int,
  val pageSize: Int,
  val count: Int,
  val totalCount: Int,
) {

  /** Not derived from [count], which can be short of a full page when unreadable items are skipped. */
  val hasMore: Boolean
    get() = page * pageSize < totalCount
}
