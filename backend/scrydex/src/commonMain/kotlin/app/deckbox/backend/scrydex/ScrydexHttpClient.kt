package app.deckbox.backend.scrydex

import io.ktor.client.HttpClient
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.logging.LogLevel
import io.ktor.client.plugins.logging.Logger
import io.ktor.client.plugins.logging.Logging
import io.ktor.http.HttpHeaders
import java.io.IOException
import java.net.InetSocketAddress
import java.net.Proxy
import java.util.concurrent.TimeUnit
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import okhttp3.Call
import okhttp3.ConnectionPool
import okhttp3.EventListener
import okhttp3.HttpUrl
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Response

internal const val API_KEY_HEADER = "X-Api-Key"
internal const val TEAM_ID_HEADER = "X-Team-ID"

/** The client for requests that carry the key. Only this module uses it, so that nothing can log or cache them. */
internal fun scrydexHttpClient(
  engine: HttpClientEngine = scrydexEngine(),
  logLevel: LogLevel = LogLevel.INFO,
  log: (String) -> Unit,
): HttpClient = HttpClient(engine) {
  // A redirect would send the key to another address
  followRedirects = false

  install(Logging) {
    level = logLevel
    logger = object : Logger {
      override fun log(message: String) = log(message)
    }
    sanitizeHeader { it.equals(API_KEY_HEADER, ignoreCase = true) || it.equals(TEAM_ID_HEADER, ignoreCase = true) }
  }
}

internal fun scrydexEngine(
  keepIdle: Duration = 30.seconds,
  configure: OkHttpClient.Builder.() -> Unit = {},
): HttpClientEngine = OkHttp.create {
  config {
    configureForScrydex(keepIdle)
    configure()
  }
}

/**
 * Keeps OkHttp from sending a request a second time by itself, since each attempt can cost a credit, and makes it say
 * when one was not sent.
 *
 * The timeouts are OkHttp's and not Ktor's, whose exception would replace [NotSentException].
 */
internal fun OkHttpClient.Builder.configureForScrydex(keepIdle: Duration = 30.seconds) {
  connectTimeout(10.seconds)
  readTimeout(30.seconds)
  callTimeout(30.seconds)

  retryOnConnectionFailure(false)
  // Without that retry, a request on a connection that the server has closed meanwhile would fail
  connectionPool(ConnectionPool(MAX_IDLE_CONNECTIONS, keepIdle.inWholeMilliseconds, TimeUnit.MILLISECONDS))
  // OkHttp repeats a request after a 503 with "Retry-After: 0", whatever its settings
  addNetworkInterceptor { chain ->
    chain.proceed(chain.request()).newBuilder().removeHeader(HttpHeaders.RetryAfter).build()
  }

  addInterceptor(NotSentInterceptor)
}

/**
 * The request failed while it was still being connected, so Scrydex did not get it.
 *
 * @property reason the name of the class of the original exception, whose text could contain anything
 */
internal class NotSentException(val reason: String) : IOException("Not sent: $reason")

/**
 * Turns a failure into a [NotSentException] if connecting had begun and no byte of the request was written. In any other
 * case, also if OkHttp reports nothing, the failure stays as it is and the request may have been sent.
 */
private object NotSentInterceptor : Interceptor {
  override fun intercept(chain: Interceptor.Chain): Response {
    val progress = Progress()
    chain.call().addEventListener(progress)
    return try {
      chain.proceed(chain.request())
    } catch (e: IOException) {
      throw if (progress.isConnecting && !progress.isSending) NotSentException(e.className) else e
    }
  }

  private class Progress : EventListener() {
    @Volatile var isConnecting = false

    @Volatile var isSending = false

    override fun proxySelectStart(call: Call, url: HttpUrl) {
      isConnecting = true
    }

    override fun connectStart(call: Call, inetSocketAddress: InetSocketAddress, proxy: Proxy) {
      isConnecting = true
    }

    override fun requestHeadersStart(call: Call) {
      isSending = true
    }
  }
}

internal val Throwable.className: String get() = this::class.simpleName ?: "Exception"

private const val MAX_IDLE_CONNECTIONS = 5
