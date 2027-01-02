package app.deckbox.backend.scrydex

import assertk.assertThat
import assertk.assertions.contains
import assertk.assertions.doesNotContain
import assertk.assertions.isEqualTo
import assertk.assertions.isInstanceOf
import assertk.assertions.isNotNull
import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import io.ktor.client.plugins.logging.LogLevel
import java.net.InetAddress
import java.net.InetSocketAddress
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.runBlocking

/** The real HTTP engine against a server on this machine. Nothing here can reach Scrydex. */
class ScrydexEngineTest {

  private val requests = AtomicInteger()
  private val logged = CopyOnWriteArrayList<String>()
  private val executor = Executors.newCachedThreadPool()
  private var answer: (HttpExchange) -> Unit = { it.send(200, Fixtures.page()) }

  private val server = HttpServer.create(InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0).apply {
    executor = this@ScrydexEngineTest.executor
    createContext("/") { exchange ->
      requests.incrementAndGet()
      answer(exchange)
    }
    start()
  }

  @AfterTest
  fun stop() {
    server.stop(0)
    executor.shutdownNow()
  }

  /** OkHttp would send it again. */
  @Test
  fun aServiceThatIsUnavailableIsAskedOnce() = runBlocking<Unit> {
    answer = {
      it.responseHeaders.add("Retry-After", "0")
      it.send(503, "")
    }

    assertThat(api().usage().exceptionOrNull()).isNotNull().isInstanceOf<ScrydexException.Rejected>()
    assertThat(requests.get()).isEqualTo(1)
  }

  /** OkHttp would send it again, since the connection had worked before. */
  @Test
  fun aLostConnectionIsNotTriedAgain() = runBlocking<Unit> {
    val api = api()
    assertThat(api.cards("en").isSuccess).isEqualTo(true)
    answer = { it.close() }

    assertThat(api.cards("en").exceptionOrNull()).isNotNull().isInstanceOf<ScrydexException.NoAnswer>()
    assertThat(requests.get()).isEqualTo(2)
  }

  @Test
  fun aTimeoutMayHaveBeenSent() = runBlocking<Unit> {
    answer = { Thread.sleep(5.seconds.inWholeMilliseconds) }

    val error = api(timeout = 300.milliseconds).usage().exceptionOrNull()

    assertThat(error).isNotNull().isInstanceOf<ScrydexException.NoAnswer>()
    assertThat(requests.get()).isEqualTo(1)
  }

  @Test
  fun aRefusedConnectionWasNotSent() = runBlocking<Unit> {
    val api = api()
    server.stop(0)

    assertThat(api.usage().exceptionOrNull()).isNotNull().isInstanceOf<ScrydexException.Unreachable>()
    assertThat(requests.get()).isEqualTo(0)
  }

  /** At a level that logs headers and bodies, which the app and the server do not use. */
  @Test
  fun theKeyAndTeamIdAreNowhere() = runBlocking<Unit> {
    val api = api(logLevel = LogLevel.ALL)
    val results = mutableListOf<Result<*>>()
    var sent: List<String?> = emptyList()
    answer = {
      sent = listOf(it.requestHeaders.getFirst("X-Api-Key"), it.requestHeaders.getFirst("X-Team-ID"))
      it.send(200, Fixtures.usage)
    }
    results += api.usage()
    for (status in listOf(400, 401, 403, 404, 429, 500)) {
      answer = { it.send(status, """{"error": "INVALID"}""") }
      results += api.cards("en", q = "x")
    }
    answer = { it.close() }
    results += api.usage()
    server.stop(0)
    results += api.usage()

    // The server did get them
    assertThat(sent).isEqualTo(listOf("fake-api-key-LEAK", "fake-team-id-LEAK"))
    val text = (logged + results.map { it.toString() + it.exceptionOrNull()?.stackTraceToString() } + KEY.toString())
      .joinToString("\n")
    assertThat(text).contains("-> X-Api-Key: ***")
    assertThat(text).contains("-> X-Team-ID: ***")
    assertThat(text).doesNotContain("LEAK")
  }

  /** OkHttp's own exception for such a key quotes it. */
  @Test
  fun aKeyThatNoHeaderCanHoldIsNowhere() = runBlocking<Unit> {
    val results = listOf("fake-këy-LEAK", "fake\nkey-LEAK").map { bad ->
      api(key = ScrydexKey(teamId = "fake-team", apiKey = bad)).usage()
    }

    val text = (logged + results.map { it.exceptionOrNull()?.stackTraceToString() }).joinToString("\n")
    assertThat(text).contains("NotAccepted")
    assertThat(text).doesNotContain("LEAK")
    assertThat(requests.get()).isEqualTo(0)
  }

  private fun api(
    key: ScrydexKey = KEY,
    timeout: Duration = 30.seconds,
    logLevel: LogLevel = LogLevel.INFO,
  ) = KtorScrydexApi(
    keySource = { key },
    baseUrl = "http://127.0.0.1:${server.address.port}",
    createClient = { scrydexHttpClient(logLevel = logLevel, timeout = timeout, log = { logged += it }) },
  )

  private fun HttpExchange.send(status: Int, body: String) {
    val bytes = body.toByteArray()
    sendResponseHeaders(status, if (bytes.isEmpty()) -1 else bytes.size.toLong())
    responseBody.use { it.write(bytes) }
  }

  private companion object {
    val KEY = ScrydexKey(teamId = "fake-team-id-LEAK", apiKey = "fake-api-key-LEAK")
  }
}
