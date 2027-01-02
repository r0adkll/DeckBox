package app.deckbox.network.direct

import app.deckbox.backend.scrydex.ScrydexApi
import app.deckbox.backend.scrydex.ScrydexCredits
import app.deckbox.backend.scrydex.ScrydexException
import app.deckbox.backend.scrydex.ScrydexResponse
import app.deckbox.core.catalog.askedByUser
import app.deckbox.core.catalog.isAskedByUser
import app.deckbox.network.catalog.ChargedFailureException
import app.deckbox.network.catalog.RequestToken
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext

/**
 * The only way for direct mode to send a request that can cost credits. It reserves them, counts what was spent and does
 * not repeat a failure that was paid for. Design 0002, "How credits are counted" (amendment 7, A3) and amendment 8
 * (maintainer decisions of 2027-01-02).
 *
 * @param keySaves [ScrydexCredentialStore.saves]. Each one makes this forget the failures.
 */
internal class PaidRequests(
  private val api: ScrydexApi,
  private val ledger: CreditLedger,
  private val calls: SharedCalls,
  private val keySaves: StateFlow<Int>,
) {

  /** @param keySave the one before its request was sent */
  private class Failure(val error: ChargedFailureException, val keySave: Int)

  /** Until a key is saved, the user asks again or the app restarts. */
  private val failures = MutableStateFlow(emptyMap<ScrydexRequest<*>, Failure>())

  /** Lets [request] be sent again. */
  fun forget(request: RequestToken) = failures.update { all -> all.filterKeys { it != request } }

  /**
   * Callers that want the same request at the same time share it. A remembered failure is forgotten if this is
   * [askedByUser].
   *
   * @param refuse gives the failure of an answer that the app has no use for. It is remembered like one of Scrydex's.
   */
  suspend fun <T> send(
    request: ScrydexRequest<T>,
    refuse: (ScrydexResponse<T>) -> ScrydexException? = { null },
  ): Result<ScrydexResponse<T>> {
    if (isAskedByUser()) forget(request)
    return calls.share(request) {
      var answer: ScrydexResponse<T>? = null
      sendAll(listOf(request)) {
        answer = it
        refuse(it)?.let { error -> Result.failure(error) } ?: Result.success(true)
      }.map { answer!! }
    }
  }

  /**
   * Sends [requests] one after the other, all or none of which fit into the limit. It ends at the first that fails, and
   * what was reserved for the others is released.
   *
   * @param onAnswer called for each answer. False ends it too, as a success. A failure is that of the request, and is
   * remembered like one of Scrydex's. Those that are remembered come as a [ChargedFailureException].
   */
  suspend fun <T> sendAll(
    requests: List<ScrydexRequest<T>>,
    onAnswer: (ScrydexResponse<T>) -> Result<Boolean>,
  ): Result<Unit> {
    requests.firstNotNullOfOrNull(::rememberedFailure)?.let { return Result.failure(it) }

    var reserved = requests.sumOf { it.credits }
    // A cancelled caller must learn that it has a reservation, or nobody would end it
    if (!withContext(NonCancellable) { ledger.reserve(reserved) }) {
      return Result.failure(DailyCreditLimitReachedException())
    }
    try {
      for (request in requests) {
        currentCoroutineContext().ensureActive()
        reserved -= request.credits
        val goesOn = sendReserved(request, onAnswer).getOrElse { return Result.failure(it) }
        if (!goesOn) break
      }
      return Result.success(Unit)
    } finally {
      if (reserved > 0) settle(reserved, spent = 0)
    }
  }

  private suspend fun <T> sendReserved(
    request: ScrydexRequest<T>,
    onAnswer: (ScrydexResponse<T>) -> Result<Boolean>,
  ): Result<Boolean> {
    val keySave = keySaves.value
    // Unless an answer says otherwise, also if this is cancelled, because the request may have been sent
    var spent = request.credits
    try {
      val answer = request.sendTo(api)
      spent = answer.fold(
        onSuccess = { it.credits.cost(request) },
        onFailure = { it.cost(request) },
      )
      val result = answer.fold(onSuccess = onAnswer, onFailure = { Result.failure(it) })
      val error = result.exceptionOrNull()
      if (error !is ScrydexException || !error.isRemembered) return result
      val charged = ChargedFailureException(request, error)
      remember(request, Failure(charged, keySave))
      return Result.failure(charged)
    } finally {
      settle(request.credits, spent)
    }
  }

  private fun rememberedFailure(request: ScrydexRequest<*>): ChargedFailureException? =
    failures.value[request]?.takeIf { it.keySave == keySaves.value }?.error

  /** Those from before the last key are of no use any more. */
  private fun remember(request: ScrydexRequest<*>, failure: Failure) = failures.update { all ->
    all.filterValues { it.keySave >= failure.keySave } + (request to failure)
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

  /**
   * Whether sending the same request again would only cost the same again: an error status, except for those that can
   * pass without a change to the request (`401`, `403` and `429`), or an answer that broke off or cannot be read. One
   * that says it was free is not remembered, and one that does not say what it cost is taken as paid for.
   */
  private val ScrydexException.isRemembered: Boolean
    get() = when (this) {
      is ScrydexException.NotFound, is ScrydexException.Incomplete, is ScrydexException.Unreadable -> true
      is ScrydexException.Rejected -> status >= 400 && status != 403
      else -> false
    } && credits?.cost.let { it == null || it > 0 }
}
