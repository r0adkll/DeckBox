package app.deckbox.network.direct

import app.deckbox.backend.scrydex.ScrydexException
import app.deckbox.backend.scrydex.ScrydexPage
import app.deckbox.backend.scrydex.ScrydexResponse
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * A call that takes every page of a list. If it fails midway, the pages it received are kept, and the next attempt asks
 * only for the missing ones. Design 0002, "How credits are counted" (amendment 7, A3).
 */
internal class PagedCall<T>(
  private val requests: PaidRequests,
  private val request: (page: Int) -> ScrydexRequest<ScrydexPage<T>>,
) {

  private data class Size(val totalCount: Int, val pageSize: Int) {
    /** An empty list has a page too. */
    val lastPage: Int get() = ((totalCount + pageSize - 1L) / pageSize).toInt().coerceAtLeast(1)
  }

  private val mutex = Mutex()

  // Both are used only while the mutex is held
  private val pages = mutableMapOf<Int, ScrydexResponse<ScrydexPage<T>>>()

  /** From the last answer, also of an earlier call, so that all pages of the next one can be reserved at once. */
  private var size: Size? = null

  /** All pages in order. They are not kept once they are returned, so calling this again asks for all of them. */
  suspend fun fetch(): Result<List<ScrydexResponse<ScrydexPage<T>>>> = mutex.withLock {
    var restarts = 0
    while (true) {
      val missing = (1..(size?.lastPage ?: 1)).filter { it !in pages }
      if (missing.isEmpty()) break

      var error: ScrydexException? = null
      requests.sendAll(missing.map(request)) { answer ->
        val isFirst = pages.isEmpty()
        val isExpected = !answer.value.isEmptyTooSoon && keep(answer)
        if (!isExpected && !isFirst) restarts++
        // A list that changes again and again would be paid for without end
        if (answer.value.isEmptyTooSoon || restarts > 1) error = ScrydexException.Unreadable(answer.credits)
        // If not, the next round asks for the pages that the new size needs
        isExpected
      }.onFailure { return Result.failure(it) }
      error?.let { return Result.failure(it) }
    }
    Result.success(pages.toSortedMap().values.toList()).also { pages.clear() }
  }

  /** @return false if the list has another size than before, and then the other pages are gone */
  private fun keep(answer: ScrydexResponse<ScrydexPage<T>>): Boolean {
    val newSize = with(answer.value) { Size(totalCount, pageSize.coerceAtLeast(1)) }
    val isSame = newSize == size
    if (!isSame) pages.clear()
    size = newSize
    pages[answer.value.page] = answer
    return isSame
  }

  /** Without this, a wrong total would be paid for, page after page. */
  private val ScrydexPage<T>.isEmptyTooSoon: Boolean
    get() = items.isEmpty() && unreadable.isEmpty() && (page - 1L) * pageSize < totalCount
}
