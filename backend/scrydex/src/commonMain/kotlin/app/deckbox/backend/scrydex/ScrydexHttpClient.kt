package app.deckbox.backend.scrydex

import io.ktor.client.HttpClient
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.logging.LogLevel
import io.ktor.client.plugins.logging.Logger
import io.ktor.client.plugins.logging.Logging
import io.ktor.http.HttpHeaders
import java.util.concurrent.TimeUnit
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import okhttp3.ConnectionPool

internal const val API_KEY_HEADER = "X-Api-Key"
internal const val TEAM_ID_HEADER = "X-Team-ID"

/** The client for requests that carry the key. Only this module uses it, so that nothing can log or cache them. */
internal fun scrydexHttpClient(
  engine: HttpClientEngine = scrydexEngine(),
  logLevel: LogLevel = LogLevel.INFO,
  timeout: Duration = 30.seconds,
  log: (String) -> Unit,
): HttpClient = HttpClient(engine) {
  // A redirect would send the key to another address
  followRedirects = false

  install(HttpTimeout) {
    connectTimeoutMillis = 10.seconds.inWholeMilliseconds
    requestTimeoutMillis = timeout.inWholeMilliseconds
    socketTimeoutMillis = timeout.inWholeMilliseconds
  }

  install(Logging) {
    level = logLevel
    logger = object : Logger {
      override fun log(message: String) = log(message)
    }
    sanitizeHeader { it.equals(API_KEY_HEADER, ignoreCase = true) || it.equals(TEAM_ID_HEADER, ignoreCase = true) }
  }
}

/** OkHttp, kept from sending a request a second time by itself: each attempt can cost a credit. */
internal fun scrydexEngine(): HttpClientEngine = OkHttp.create {
  config {
    retryOnConnectionFailure(false)
    // Without that retry, a request on a connection that the server has closed meanwhile would fail
    connectionPool(ConnectionPool(MAX_IDLE_CONNECTIONS, KEEP_ALIVE_SECONDS, TimeUnit.SECONDS))
    // OkHttp repeats a request after a 503 with "Retry-After: 0", whatever its settings
    addNetworkInterceptor { chain ->
      chain.proceed(chain.request()).newBuilder().removeHeader(HttpHeaders.RetryAfter).build()
    }
  }
}

private const val MAX_IDLE_CONNECTIONS = 5
private const val KEEP_ALIVE_SECONDS = 30L
