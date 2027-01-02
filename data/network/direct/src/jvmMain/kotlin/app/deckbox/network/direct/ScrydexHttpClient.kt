package app.deckbox.network.direct

import app.deckbox.core.logging.LogPriority
import app.deckbox.core.logging.bark
import io.ktor.client.HttpClient
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.logging.LogLevel
import io.ktor.client.plugins.logging.Logger
import io.ktor.client.plugins.logging.Logging
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.header
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

internal const val SCRYDEX_URL = "https://api.scrydex.com"

private const val API_KEY_HEADER = "X-Api-Key"
private const val TEAM_ID_HEADER = "X-Team-ID"

/**
 * The client for requests that carry the user's key. It is separate from the app's other client, so that nothing else
 * can send the key, and so that no answer is cached.
 */
internal fun scrydexHttpClient(
  engine: HttpClientEngine = OkHttp.create(),
  logLevel: LogLevel = LogLevel.INFO,
  requestTimeout: Duration = 30.seconds,
): HttpClient = HttpClient(engine) {
  // A redirect would send the key to another address
  followRedirects = false

  install(HttpTimeout) {
    connectTimeoutMillis = 10.seconds.inWholeMilliseconds
    requestTimeoutMillis = requestTimeout.inWholeMilliseconds
  }

  install(Logging) {
    level = logLevel
    logger = object : Logger {
      override fun log(message: String) {
        bark(LogPriority.INFO) { message }
      }
    }
    sanitizeHeader { it.equals(API_KEY_HEADER, ignoreCase = true) || it.equals(TEAM_ID_HEADER, ignoreCase = true) }
  }
}

/**
 * Whether both can be sent as headers. The exception that OkHttp throws for one that cannot quotes it, and would end
 * up in the log.
 */
internal val ScrydexCredentials.canBeSent: Boolean
  get() = listOf(teamId, apiKey).all { text -> text.isNotEmpty() && text.all { it in '!'..'~' } }

/** Puts [credentials] on this request only. */
internal fun HttpRequestBuilder.scrydexCredentials(credentials: ScrydexCredentials) {
  require(credentials.canBeSent) { "The credentials cannot be sent as headers" }
  header(API_KEY_HEADER, credentials.apiKey)
  header(TEAM_ID_HEADER, credentials.teamId)
}
