package app.deckbox.network.direct

import app.deckbox.backend.scrydex.ScrydexCredits
import app.deckbox.backend.scrydex.ScrydexException
import app.deckbox.backend.scrydex.dto.ScrydexUsage
import app.deckbox.common.test.time.FakeFatherTime
import app.deckbox.core.time.nowInstant
import app.deckbox.network.direct.KeyCheck.FailureReason
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEqualTo
import kotlin.test.Test
import kotlin.test.assertFailsWith
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest

/** What the client makes of an answer is tested in `:backend:scrydex`, as are its time limits and its headers. */
class ScrydexKeyCheckerTest {

  private val fatherTime = FakeFatherTime()
  private val now = fatherTime.nowInstant()
  private val credentials = ScrydexCredentials(teamId = "fake-team-id", apiKey = "fake-api-key-4f2a")

  private val api = FakeScrydexApi()
  private val checker = UsageKeyChecker(fatherTime, api)
  private val credits = ScrydexCredits(cost = null, remaining = null)

  @Test
  fun asksForTheUsageOnceWithTheKey() = runTest {
    api.answer = { answerOf(ScrydexUsage()) }

    checker.check(credentials)

    assertThat(api.sent).containsExactly("usage")
    assertThat(api.checkedKeys.map { it?.teamId to it?.apiKey }).containsExactly("fake-team-id" to "fake-api-key-4f2a")
  }

  @Test
  fun anAcceptedKeyHasItsUsage() = runTest {
    api.answer = { answerOf(ScrydexUsage(totalCreditsConsumed = 5_310, allocatedCredits = 5_000)) }

    assertThat(checker.check(credentials))
      .isEqualTo(KeyCheck.Valid(CreditUsage(used = 5_310, total = 5_000), now))
  }

  @Test
  fun anAcceptedKeyWithoutUsableFiguresStillWorks() = runTest {
    for (usage in listOf(ScrydexUsage(), ScrydexUsage(totalCreditsConsumed = 1), ScrydexUsage(allocatedCredits = 1))) {
      api.answer = { answerOf(usage) }
      assertThat(checker.check(credentials), "$usage").isEqualTo(KeyCheck.Valid(usage = null, now))
    }
  }

  @Test
  fun eachFailureHasItsResult() = runTest {
    val network = KeyCheck.Failed(FailureReason.Network)
    val server = KeyCheck.Failed(FailureReason.Server)
    val results = mapOf(
      ScrydexException.NotAccepted(credits) to KeyCheck.NotAccepted,
      // The key could not be sent as a header, so Scrydex cannot have issued it
      ScrydexException.NotAccepted(credits = null) to KeyCheck.NotAccepted,
      ScrydexException.CreditCapReached(credits) to KeyCheck.CreditCapReached,
      ScrydexException.Unreachable("UnknownHostException") to network,
      ScrydexException.NoAnswer("SocketTimeoutException") to network,
      ScrydexException.Incomplete(credits, "EOFException") to network,
      ScrydexException.Unreadable(credits) to server,
      ScrydexException.NotFound(credits) to server,
      ScrydexException.RateLimited(credits, limit = null, remaining = null, reset = null) to server,
      ScrydexException.Rejected(credits, status = 502, code = null) to server,
    )
    for ((error, result) in results) {
      api.answer = { Result.failure(error) }
      assertThat(checker.check(credentials), "$error").isEqualTo(result)
    }
  }

  @Test
  fun aCancelledCheckHasNoResult() = runTest {
    api.answer = { throw CancellationException() }

    assertFailsWith<CancellationException> { checker.check(credentials) }
  }
}
