package app.deckbox.network.direct

import app.deckbox.backend.scrydex.ScrydexApi
import app.deckbox.backend.scrydex.ScrydexCredits
import app.deckbox.backend.scrydex.ScrydexException
import app.deckbox.backend.scrydex.ScrydexResponse
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext

/**
 * The only way for direct mode to send a request that can cost credits. It reserves them, counts what was spent and does
 * not repeat a failure that was paid for. Design 0002, "How credits are counted" (amendment 7, A3).
 */
internal class PaidRequests(
  private val api: ScrydexApi,
  private val ledger: CreditLedger,
  private val calls: SharedCalls,
) {

  /** Until the app restarts. Retry has to forget its request here (#652). */
  private val failures = MutableStateFlow(emptyMap<ScrydexRequest<*>, ScrydexException>())

  /** Callers that want the same request at the same time share it. */
  suspend fun <T> send(request: ScrydexRequest<T>): Result<ScrydexResponse<T>> = calls.share(request) {
    var answer: ScrydexResponse<T>? = null
    sendAll(listOf(request)) {
      answer = it
      true
    }.map { answer!! }
  }

  /**
   * Sends [requests] one after the other, all or none of which fit into the limit. It ends at the first that fails, and
   * what was reserved for the others is released.
   *
   * @param onAnswer called for each answer. False ends it too, as a success.
   */
  suspend fun <T> sendAll(
    requests: List<ScrydexRequest<T>>,
    onAnswer: (ScrydexResponse<T>) -> Boolean,
  ): Result<Unit> {
    requests.firstNotNullOfOrNull { failures.value[it] }?.let { return Result.failure(it) }

    var reserved = requests.sumOf { it.credits }
    // A cancelled caller must learn that it has a reservation, or nobody would end it
    if (!withContext(NonCancellable) { ledger.reserve(reserved) }) {
      return Result.failure(DailyCreditLimitReachedException())
    }
    try {
      for (request in requests) {
        currentCoroutineContext().ensureActive()
        reserved -= request.credits
        val answer = sendReserved(request).getOrElse { return Result.failure(it) }
        if (!onAnswer(answer)) break
      }
      return Result.success(Unit)
    } finally {
      if (reserved > 0) settle(reserved, spent = 0)
    }
  }

  /** Makes [request] fail with [error] from now on, without sending it. */
  fun remember(request: ScrydexRequest<*>, error: ScrydexException) = failures.update { it + (request to error) }

  private suspend fun <T> sendReserved(request: ScrydexRequest<T>): Result<ScrydexResponse<T>> {
    // Unless an answer says otherwise, also if this is cancelled, because the request may have been sent
    var spent = request.credits
    try {
      val result = request.sendTo(api)
      spent = result.fold(
        onSuccess = { it.credits.cost(request) },
        onFailure = { it.cost(request) },
      )
      val error = result.exceptionOrNull()
      if (error is ScrydexException && error.isRemembered) remember(request, error)
      return result
    } finally {
      settle(request.credits, spent)
    }
  }

  private suspend fun settle(reserved: Int, spent: Int) = withContext(NonCancellable) {
    ledger.settle(reserved, spent)
  }

  private fun ScrydexCredits?.cost(request: ScrydexRequest<*>): Int = this?.cost?.coerceAtLeast(0) ?: request.credits

  private fun Throwable.cost(request: ScrydexRequest<*>): Int = when (this) {
    is ScrydexException.NoKey,
    is ScrydexException.Refused,
    is ScrydexException.Unreachable,
    -> 0
    is ScrydexException.NotAccepted -> credits?.cost?.coerceAtLeast(0) ?: 0
    is ScrydexException -> credits.cost(request)
    else -> request.credits
  }

  /** An error status, except for those that can pass without a change to the request: `401`, `403` and `429`. */
  private val ScrydexException.isRemembered: Boolean
    get() = when (this) {
      is ScrydexException.NotFound -> true
      is ScrydexException.Rejected -> status >= 400 && status != 403
      else -> false
    }
}
