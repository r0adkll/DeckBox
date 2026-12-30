package app.deckbox.network

import app.deckbox.core.di.AppScope
import app.deckbox.core.logging.LogPriority
import app.deckbox.core.logging.bark
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn
import io.ktor.client.HttpClient
import io.ktor.client.plugins.cache.HttpCache
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.logging.LogLevel
import io.ktor.client.plugins.logging.Logger
import io.ktor.client.plugins.logging.Logging
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.json.Json

internal val ApiJson = Json {
  isLenient = true
  ignoreUnknownKeys = true
}

@ContributesTo(AppScope::class)
interface HttpClientModule {

  @SingleIn(AppScope::class)
  @Provides
  fun provideHttpClient(): HttpClient {
    return HttpClient {
      install(ContentNegotiation) {
        json(ApiJson)
      }

      install(HttpCache)

      install(Logging) {
        level = LogLevel.INFO
        logger = object : Logger {
          override fun log(message: String) {
            bark(LogPriority.INFO) { message }
          }
        }
      }
    }
  }
}
