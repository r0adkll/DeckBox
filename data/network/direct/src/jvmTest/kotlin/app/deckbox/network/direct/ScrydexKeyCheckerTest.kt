package app.deckbox.network.direct

import app.deckbox.common.test.time.FakeFatherTime
import app.deckbox.core.time.nowInstant
import app.deckbox.network.direct.KeyCheck.FailureReason
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.hasSize
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.HttpTimeoutCapability
import io.ktor.client.request.HttpResponseData
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import java.io.IOException
import java.net.UnknownHostException
import kotlin.test.Test
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

class ScrydexKeyCheckerTest {

  private val fatherTime = FakeFatherTime()
  private val now = fatherTime.nowInstant()
  private val credentials = ScrydexCredentials(teamId = "fake-team-id", apiKey = "fake-api-key-4f2a")

  @Test
  fun asksTheUsageEndpointOnceWithTheKey() = runTest {
    val engine = MockEngine { respond(usage()) }

    checker(engine).check(credentials)

    assertThat(engine.requestHistory).hasSize(1)
    val request = engine.requestHistory.single()
    assertThat(request.method).isEqualTo(HttpMethod.Get)
    assertThat(request.url.toString()).isEqualTo("https://api.scrydex.com/account/v1/usage")
    assertThat(request.headers["X-Api-Key"]).isEqualTo("fake-api-key-4f2a")
    assertThat(request.headers["X-Team-ID"]).isEqualTo("fake-team-id")
  }

  @Test
  fun anAcceptedKeyHasItsUsage() = runTest {
    assertThat(checkOf(HttpStatusCode.OK, usage(used = 5_310, total = 5_000)))
      .isEqualTo(KeyCheck.Valid(CreditUsage(used = 5_310, total = 5_000), now))
  }

  @Test
  fun anAcceptedKeyWithoutUsableFiguresStillWorks() = runTest {
    for (body in listOf("{}", """{"data": {}}""", """{"data": {"total_credits_consumed": "many"}}""")) {
      assertThat(checkOf(HttpStatusCode.OK, body), body).isEqualTo(KeyCheck.Valid(usage = null, now))
    }
  }

  @Test
  fun aWrongKeyOrTeamIdIsNotAccepted() = runTest {
    val body = """{"error": {"message": "Invalid credentials", "code": "INVALID_CREDENTIALS"}}"""

    assertThat(checkOf(HttpStatusCode.Unauthorized, body)).isEqualTo(KeyCheck.NotAccepted)
    assertThat(checkOf(HttpStatusCode.Unauthorized, "")).isEqualTo(KeyCheck.NotAccepted)
  }

  /** The answer has not been seen, so each shape that Scrydex's errors have counts. */
  @Test
  fun theCreditCapIsRecognised() = runTest {
    val bodies = listOf(
      """{"error": "CREDIT_CAP_HIT", "message": "Cap"}""",
      """{"error": {"message": "Cap", "code": "CREDIT_CAP_HIT"}}""",
      """{"error": "Cap", "code": "CREDIT_CAP_HIT"}""",
    )
    for (body in bodies) {
      assertThat(checkOf(HttpStatusCode.Forbidden, body), body).isEqualTo(KeyCheck.CreditCapReached)
    }
  }

  @Test
  fun anyOtherAnswerSaysNothingAboutTheKey() = runTest {
    val failed = KeyCheck.Failed(FailureReason.Server)

    assertThat(checkOf(HttpStatusCode.Forbidden, """{"error": "Other"}""")).isEqualTo(failed)
    assertThat(checkOf(HttpStatusCode.OK, "<html>Sign in to this network</html>")).isEqualTo(failed)
    for (status in listOf(HttpStatusCode.NotFound, HttpStatusCode.TooManyRequests, HttpStatusCode.BadGateway)) {
      assertThat(checkOf(status, ""), "$status").isEqualTo(failed)
    }
  }

  @Test
  fun aRequestWithoutAnAnswerIsANetworkFailure() = runTest {
    for (error in listOf(UnknownHostException("api.scrydex.com"), IOException("reset"))) {
      assertThat(checker(MockEngine { throw error }).check(credentials))
        .isEqualTo(KeyCheck.Failed(FailureReason.Network))
    }
  }

  @Test
  fun aConnectionAndARequestHaveATimeLimit() = runTest {
    val engine = MockEngine { respond(usage()) }

    checker(engine).check(credentials)

    val limits = engine.requestHistory.single().getCapabilityOrNull(HttpTimeoutCapability)
    assertThat(limits?.connectTimeoutMillis).isEqualTo(10_000)
    assertThat(limits?.requestTimeoutMillis).isEqualTo(30_000)
  }

  @Test
  fun aRequestThatIsNeverAnsweredEnds() = runTest {
    val client = scrydexHttpClient(MockEngine { awaitCancellation() }, requestTimeout = 50.milliseconds)

    // The engine does not run on the test's clock
    val check = withContext(Dispatchers.Default) {
      withTimeoutOrNull(5.seconds) { UsageKeyChecker(fatherTime) { client }.check(credentials) }
    }

    assertThat(check).isEqualTo(KeyCheck.Failed(FailureReason.Network))
  }

  @Test
  fun aRedirectDoesNotTakeTheKeyElsewhere() = runTest {
    val engine = MockEngine {
      respond("", HttpStatusCode.Found, headersOf(HttpHeaders.Location, "https://example.com/"))
    }

    assertThat(checker(engine).check(credentials)).isEqualTo(KeyCheck.Failed(FailureReason.Server))
    assertThat(engine.requestHistory.map { it.url.host }).containsExactly("api.scrydex.com")
  }

  @Test
  fun aKeyThatNoHeaderCanHoldIsNotSent() = runTest {
    val engine = MockEngine { respond(usage()) }

    for (text in listOf("fake key", "fake-këy", "fake\nkey", "")) {
      assertThat(checker(engine).check(ScrydexCredentials("fake-team-id", text)), text)
        .isEqualTo(KeyCheck.NotAccepted)
      assertThat(checker(engine).check(ScrydexCredentials(text, "fake-api-key")), text)
        .isEqualTo(KeyCheck.NotAccepted)
    }
    assertThat(engine.requestHistory).isEmpty()
  }

  private suspend fun checkOf(status: HttpStatusCode, body: String): KeyCheck =
    checker(MockEngine { respond(body, status) }).check(credentials)

  private fun checker(engine: MockEngine) = UsageKeyChecker(fatherTime) { scrydexHttpClient(engine) }

  private fun MockRequestHandleScope.respond(body: String): HttpResponseData = respond(body, HttpStatusCode.OK)
}

internal fun usage(used: Int = 92, total: Int = 5_000) =
  """{"data": {"total_credits_consumed": $used, "credits_remaining": 0, "allocated_credits": $total}}"""
