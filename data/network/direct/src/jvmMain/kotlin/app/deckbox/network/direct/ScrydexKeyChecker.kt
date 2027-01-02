package app.deckbox.network.direct

import app.deckbox.backend.scrydex.ScrydexApi
import app.deckbox.backend.scrydex.ScrydexException
import app.deckbox.backend.scrydex.dto.ScrydexUsage
import app.deckbox.core.time.FatherTime
import app.deckbox.core.time.nowInstant

/** Asks Scrydex about a key. Every failure is a [KeyCheck], without the text of an exception or a response. */
internal fun interface ScrydexKeyChecker {
  suspend fun check(credentials: ScrydexCredentials): KeyCheck
}

/** Sends one request to the usage endpoint, which costs no credit. */
internal class UsageKeyChecker(
  private val fatherTime: FatherTime,
  private val api: ScrydexApi,
) : ScrydexKeyChecker {

  override suspend fun check(credentials: ScrydexCredentials): KeyCheck =
    api.usage(credentials.toKey()).fold(
      onSuccess = { KeyCheck.Valid(it.value.toCreditUsage(), fatherTime.nowInstant()) },
      onFailure = { it.toKeyCheck() },
    )

  private fun ScrydexUsage.toCreditUsage(): CreditUsage? {
    return CreditUsage(
      used = totalCreditsConsumed ?: return null,
      total = allocatedCredits ?: return null,
    )
  }

  private fun Throwable.toKeyCheck(): KeyCheck = when (this) {
    is ScrydexException.NotAccepted -> KeyCheck.NotAccepted
    is ScrydexException.CreditCapReached -> KeyCheck.CreditCapReached
    is ScrydexException.Unreachable,
    is ScrydexException.NoAnswer,
    is ScrydexException.Incomplete,
    -> KeyCheck.Failed(KeyCheck.FailureReason.Network)
    else -> KeyCheck.Failed(KeyCheck.FailureReason.Server)
  }
}
