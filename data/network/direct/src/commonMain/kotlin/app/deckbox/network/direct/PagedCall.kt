package app.deckbox.network.direct

import app.deckbox.backend.scrydex.ScrydexException
import app.deckbox.backend.scrydex.ScrydexPage
import app.deckbox.backend.scrydex.ScrydexResponse
import app.deckbox.core.catalog.askedByUser
import app.deckbox.core.catalog.isAskedByUser
import kotlin.concurrent.Volatile
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * A call that takes every page of a list. If it fails midway, the pages it received are kept, and the next attempt asks
 * only for the missing ones. Design 0002, "How credits are counted" (amendment 7, A3).
 *
 * @param transform makes the result of all pages in order
 */
internal class PagedCall<T, R>(
  private val requests: PaidRequests,
  private val calls: SharedCalls,
  private val request: (page: Int) -> ScrydexRequest<ScrydexPage<T>>,
  private val transform: (List<ScrydexResponse<ScrydexPage<T>>>) -> R,
) {

  /** What was paid for. Until someone [takes][take] it, [fetch] gives it again instead of sending anything. */
  inner class Parcel(val value: R) {
    fun take(): R {
      parcel.compareAndSet(this, null)
      return value
    }
  }

  private val parcel = MutableStateFlow<Parcel?>(null)

  private data class Size(val totalCount: Int, val pageSize: Int) {
    /** An empty list has a page too. */
    val lastPage: Int get() = ((totalCount + pageSize - 1L) / pageSize).toInt().coerceAtLeast(1)
  }

  private val mutex = Mutex()

  /** Used only while the mutex is held. */
  private val pages = mutableMapOf<Int, ScrydexResponse<ScrydexPage<T>>>()

  /** From the last answer, also of an earlier call, so that all pages of the next one can be reserved at once. */
  @Volatile
  private var size: Size? = null

  /**
   * Everything again, once the last result was taken. Callers at the same time share one call.
   *
   * If this is [askedByUser], what nobody has taken is dropped, because the user wants a new one, and so are the
   * failures of the pages. Pages that were received before one failed are still not asked for again.
   *
   * The caller must [take][Parcel.take] the result only when nothing can keep it from its own caller any more, which a
   * cancellation does until the last suspending call is over.
   */
  suspend fun fetch(): Result<Parcel> {
    if (isAskedByUser()) {
      parcel.value = null
      for (page in 1..(size?.lastPage ?: 1)) requests.forget(request(page))
    }
    return calls.share(this) { fetchOnce() }
  }

  /** One that is cancelled can still be ending when the next one starts, which then waits for its last page. */
  private suspend fun fetchOnce(): Result<Parcel> = mutex.withLock {
    parcel.value?.let { return Result.success(it) }

    var restarts = 0
    while (true) {
      val missing = (1..(size?.lastPage ?: 1)).filter { it !in pages }
      if (missing.isEmpty()) break

      requests.sendAll(missing.map(request)) { answer ->
        val isFirst = pages.isEmpty()
        val isExpected = !answer.value.isEmptyTooSoon && keep(answer)
        if (!isExpected && !isFirst) restarts++
        // A list that changes again and again would be paid for without end
        if (answer.value.isEmptyTooSoon || restarts > 1) {
          // Or the next attempt would not ask for this page, and pay for the others
          pages.remove(answer.value.page)
          Result.failure(ScrydexException.Unreadable(answer.credits))
        } else {
          // If not, the next round asks for the pages that the new size needs
          Result.success(isExpected)
        }
      }.onFailure { return Result.failure(it) }
    }
    val result = Parcel(transform(pages.toSortedMap().values.toList()))
    parcel.value = result
    pages.clear()
    Result.success(result)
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
