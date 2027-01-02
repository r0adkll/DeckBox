package app.deckbox.network.direct

import app.deckbox.core.time.FatherTime
import app.deckbox.core.time.nowInstant
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull

/** Asks Scrydex about a key. Every failure is a [KeyCheck], without the text of an exception or a response. */
internal fun interface ScrydexKeyChecker {
  suspend fun check(credentials: ScrydexCredentials): KeyCheck
}

/**
 * Sends one request to the usage endpoint, which costs no credit.
 *
 * The answers are described in `docs/research/scrydex-live-verification.md`. That of a reached credit cap comes from
 * Scrydex's documentation and has not been seen.
 *
 * @param createClient called for the first check, because a client is slow to create
 */
internal class UsageKeyChecker(
  private val fatherTime: FatherTime,
  createClient: () -> HttpClient = { scrydexHttpClient() },
) : ScrydexKeyChecker {

  private val client by lazy(createClient)

  override suspend fun check(credentials: ScrydexCredentials): KeyCheck {
    // Scrydex cannot have issued such a key
    if (!credentials.canBeSent) return KeyCheck.NotAccepted
    return try {
      val response = client.get(SCRYDEX_URL + USAGE_PATH) { scrydexCredentials(credentials) }
      checkOf(response)
    } catch (e: CancellationException) {
      throw e
    } catch (_: IOException) {
      KeyCheck.Failed(KeyCheck.FailureReason.Network)
    } catch (_: Exception) {
      KeyCheck.Failed(KeyCheck.FailureReason.Server)
    }
  }

  private suspend fun checkOf(response: HttpResponse): KeyCheck = when (response.status) {
    HttpStatusCode.OK -> when (val body = response.json()) {
      null -> KeyCheck.Failed(KeyCheck.FailureReason.Server)
      else -> KeyCheck.Valid(usageOf(body), fatherTime.nowInstant())
    }
    HttpStatusCode.Unauthorized -> KeyCheck.NotAccepted
    HttpStatusCode.Forbidden ->
      if (CREDIT_CAP_HIT in errorCodes(response.json())) {
        KeyCheck.CreditCapReached
      } else {
        KeyCheck.Failed(KeyCheck.FailureReason.Server)
      }
    else -> KeyCheck.Failed(KeyCheck.FailureReason.Server)
  }

  private fun usageOf(body: JsonObject): CreditUsage? {
    val data = body["data"] as? JsonObject ?: return null
    return CreditUsage(
      used = data["total_credits_consumed"].int ?: return null,
      total = data["allocated_credits"].int ?: return null,
    )
  }

  /** Scrydex's `error` is a text in some answers, and an object with a `code` in others. */
  private fun errorCodes(body: JsonObject?): List<String> {
    val error = body?.get("error")
    return listOfNotNull(error.text, (error as? JsonObject)?.get("code").text, body?.get("code").text)
  }

  private suspend fun HttpResponse.json(): JsonObject? = try {
    Json.parseToJsonElement(bodyAsText()) as? JsonObject
  } catch (_: SerializationException) {
    null
  }

  private val JsonElement?.int: Int? get() = (this as? JsonPrimitive)?.intOrNull
  private val JsonElement?.text: String? get() = (this as? JsonPrimitive)?.contentOrNull
}

private const val USAGE_PATH = "/account/v1/usage"
private const val CREDIT_CAP_HIT = "CREDIT_CAP_HIT"
