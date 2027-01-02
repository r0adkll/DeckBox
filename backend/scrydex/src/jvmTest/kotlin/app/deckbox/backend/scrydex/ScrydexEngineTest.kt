package app.deckbox.backend.scrydex

import assertk.Assert
import assertk.assertThat
import assertk.assertions.contains
import assertk.assertions.doesNotContain
import assertk.assertions.hasSize
import assertk.assertions.isEqualTo
import assertk.assertions.isInstanceOf
import assertk.assertions.isNotNull
import assertk.assertions.prop
import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import io.ktor.client.plugins.logging.LogLevel
import java.io.IOException
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.NoRouteToHostException
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketAddress
import java.net.SocketException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger
import javax.net.SocketFactory
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient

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

  /** The server has closed it by then, and a request on it would be lost. */
  @Test
  fun anIdleConnectionIsNotUsedAgain() = runBlocking<Unit> {
    val ports = CopyOnWriteArrayList<Int>()
    answer = {
      ports += it.remoteAddress.port
      it.send(200, Fixtures.page())
    }
    val api = api(keepIdle = 100.milliseconds)

    api.cards("en")
    api.cards("en")
    delay(500.milliseconds)
    api.cards("en")

    assertThat(ports.toSet()).hasSize(2)
  }

  @Test
  fun theLimitsOfTheClient() {
    val client = OkHttpClient.Builder().apply { configureForScrydex() }.build()

    assertThat(client.connectTimeoutMillis).isEqualTo(10_000)
    assertThat(client.readTimeoutMillis).isEqualTo(30_000)
    assertThat(client.callTimeoutMillis).isEqualTo(30_000)
  }

  @Test
  fun aTimeoutAfterSendingMayHaveBeenCharged() = runBlocking<Unit> {
    answer = { Thread.sleep(5.seconds.inWholeMilliseconds) }

    for (api in listOf(api { callTimeout(300.milliseconds) }, api { readTimeout(300.milliseconds) })) {
      assertThat(api.usage().exceptionOrNull()).isNotNull().isInstanceOf<ScrydexException.NoAnswer>()
    }
    assertThat(requests.get()).isEqualTo(2)
  }

  @Test
  fun aRefusedConnectionWasNotSent() = runBlocking<Unit> {
    val api = api()
    server.stop(0)

    assertThat(api.usage()).wasNotSent("ConnectException")
    assertThat(requests.get()).isEqualTo(0)
  }

  @Test
  fun aFailureToConnectWasNotSent() = runBlocking<Unit> {
    val failures = listOf(SocketException("LEAK"), NoRouteToHostException("LEAK"), SocketTimeoutException("LEAK"))
    for (failure in failures) {
      val api = api { socketFactory(Sockets { throw failure }) }
      assertThat(api.usage()).wasNotSent(failure::class.simpleName!!)
    }
    val api = api(baseUrl = "http://nowhere.invalid") { dns { host -> throw UnknownHostException("LEAK $host") } }
    assertThat(api.usage()).wasNotSent("UnknownHostException")
  }

  @Test
  fun aTimeoutWhileConnectingWasNotSent() = runBlocking<Unit> {
    val api = api {
      callTimeout(300.milliseconds)
      // Like a server that does not answer: it ends when OkHttp closes the socket
      socketFactory(
        Sockets { socket ->
          while (!socket.isClosed) Thread.sleep(10)
          throw SocketException("Socket closed")
        },
      )
    }

    assertThat(api.usage().exceptionOrNull()).isNotNull().isInstanceOf<ScrydexException.Unreachable>()
  }

  @Test
  fun aFailedTlsHandshakeWasNotSent() = runBlocking<Unit> {
    val reset: (Socket) -> Unit = {
      it.getInputStream().read()
      it.setSoLinger(true, 0)
      it.close()
    }
    val plainText: (Socket) -> Unit = {
      it.getInputStream().read()
      it.getOutputStream().write("HTTP/1.1 400 Bad Request\r\n\r\n".toByteArray())
    }
    val stalled: (Socket) -> Unit = {}

    for (behaviour in listOf(reset, plainText, stalled)) {
      withSocket(behaviour) { port ->
        val api = api(baseUrl = "https://127.0.0.1:$port") { readTimeout(300.milliseconds) }
        assertThat(api.usage().exceptionOrNull()).isNotNull().isInstanceOf<ScrydexException.Unreachable>()
      }
    }
    withSocket(stalled) { port ->
      val api = api(baseUrl = "https://127.0.0.1:$port") { callTimeout(300.milliseconds) }
      assertThat(api.usage().exceptionOrNull()).isNotNull().isInstanceOf<ScrydexException.Unreachable>()
    }
  }

  @Test
  fun anAnswerWhoseBodyBreaksOffKeepsItsStatusAndCredits() = runBlocking<Unit> {
    for (isCut in listOf(true, false)) {
      for (status in listOf(200, 400, 401, 403, 404, 429, 500)) {
        val cost = if (status == 401) "" else "x-credits-cost: 1\r\nx-credits-remaining: 41\r\n"
        val behaviour: (Socket) -> Unit = {
          it.getInputStream().read(ByteArray(8192))
          it.getOutputStream().write("HTTP/1.1 $status X\r\n${cost}Content-Length: 500\r\n\r\n{\"da".toByteArray())
          if (isCut) it.close()
        }
        withSocket(behaviour) { port ->
          val error = api(baseUrl = "http://127.0.0.1:$port") { readTimeout(300.milliseconds) }
            .cards("en").exceptionOrNull() as ScrydexException

          val credits = if (status == 401) ScrydexCredits(null, null) else ScrydexCredits(1, 41)
          assertThat(error.credits, "credits of $status").isEqualTo(credits)
          when (status) {
            200 -> assertThat(error).isInstanceOf<ScrydexException.Incomplete>()
            401 -> assertThat(error).isInstanceOf<ScrydexException.NotAccepted>()
            404 -> assertThat(error).isInstanceOf<ScrydexException.NotFound>()
            429 -> assertThat(error).isInstanceOf<ScrydexException.RateLimited>()
            else -> assertThat((error as ScrydexException.Rejected).status).isEqualTo(status)
          }
        }
      }
    }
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
    baseUrl: String = "http://127.0.0.1:${server.address.port}",
    logLevel: LogLevel = LogLevel.INFO,
    keepIdle: Duration = 30.seconds,
    configure: OkHttpClient.Builder.() -> Unit = {},
  ) = KtorScrydexApi(
    keySource = { key },
    baseUrl = baseUrl,
    createClient = { scrydexHttpClient(scrydexEngine(keepIdle, configure), logLevel, log = { logged += it }) },
  )

  /** A server that does [behaviour] with each connection, which stays open until [block] is done. */
  private suspend fun withSocket(behaviour: (Socket) -> Unit, block: suspend (port: Int) -> Unit) {
    val accepted = CopyOnWriteArrayList<Socket>()
    ServerSocket(0, 50, InetAddress.getByName("127.0.0.1")).use { listener ->
      executor.execute {
        while (!listener.isClosed) {
          try {
            val socket = listener.accept()
            accepted += socket
            behaviour(socket)
          } catch (_: IOException) {
            // The listener or the client is done
          }
        }
      }
      block(listener.localPort)
    }
    accepted.forEach(Socket::close)
  }

  /** Sockets that do [onConnect] instead of connecting. */
  private class Sockets(private val onConnect: (Socket) -> Unit) : SocketFactory() {
    override fun createSocket(): Socket = object : Socket() {
      override fun connect(endpoint: SocketAddress?, timeout: Int) = onConnect(this)
    }

    override fun createSocket(host: String?, port: Int) = error("Not used")
    override fun createSocket(host: String?, port: Int, localHost: InetAddress?, localPort: Int) = error("Not used")
    override fun createSocket(host: InetAddress?, port: Int) = error("Not used")
    override fun createSocket(host: InetAddress?, port: Int, local: InetAddress?, localPort: Int) = error("Not used")
  }

  private fun Assert<Result<*>>.wasNotSent(reason: String) = transform { it.exceptionOrNull() }.isNotNull()
    .isInstanceOf<ScrydexException.Unreachable>()
    .prop("reason") { it.reason }.isEqualTo(reason)

  private fun HttpExchange.send(status: Int, body: String) {
    val bytes = body.toByteArray()
    sendResponseHeaders(status, if (bytes.isEmpty()) -1 else bytes.size.toLong())
    responseBody.use { it.write(bytes) }
  }

  private companion object {
    val KEY = ScrydexKey(teamId = "fake-team-id-LEAK", apiKey = "fake-api-key-LEAK")
  }
}
