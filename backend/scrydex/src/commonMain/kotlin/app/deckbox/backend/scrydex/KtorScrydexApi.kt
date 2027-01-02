package app.deckbox.backend.scrydex

import app.deckbox.backend.scrydex.ScrydexApi.Companion.PAGE_SIZE
import app.deckbox.backend.scrydex.dto.DataEnvelope
import app.deckbox.backend.scrydex.dto.PageEnvelope
import app.deckbox.backend.scrydex.dto.ScrydexExpansion
import app.deckbox.backend.scrydex.dto.ScrydexJson
import app.deckbox.backend.scrydex.dto.ScrydexPokemonCard
import app.deckbox.backend.scrydex.dto.ScrydexUsage
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.appendPathSegments
import io.ktor.http.encodeURLParameter
import io.ktor.http.fromHttpToGmtDate
import java.net.ConnectException
import java.net.NoRouteToHostException
import java.net.UnknownHostException
import javax.net.ssl.SSLHandshakeException
import javax.net.ssl.SSLPeerUnverifiedException
import kotlin.time.Instant
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.flow
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/**
 * [ScrydexApi] over Ktor. What the requests and answers look like is in `docs/research/scrydex-live-verification.md`.
 *
 * @param createClient called for the first request, because a client is slow to create
 */
class KtorScrydexApi internal constructor(
  private val keySource: ScrydexKeySource,
  private val baseUrl: String = SCRYDEX_URL,
  createClient: () -> HttpClient,
) : ScrydexApi {

  /** @param log takes one line for each request and answer, in which the key and team id are hidden */
  constructor(keySource: ScrydexKeySource, log: (String) -> Unit = {}) :
    this(keySource, createClient = { scrydexHttpClient(log = log) })

  private val client by lazy(createClient)

  override suspend fun expansions(language: String?, page: Int) = getPage(
    path = listOfNotNull(POKEMON, VERSION, language, "expansions"),
    page = page,
    serializer = ScrydexExpansion.serializer(),
  )

  override fun expansionPages(language: String?, firstPage: Int) = flow {
    var page: Int? = firstPage
    while (page != null) {
      val result = expansions(language, page)
      emit(result)
      page = result.getOrNull()?.value?.nextPage
    }
  }

  override suspend fun expansionCards(
    language: String?,
    expansionId: String,
    page: Int,
  ): Result<ScrydexResponse<ScrydexPage<ScrydexPokemonCard>>> {
    if (!expansionId.canBeId) return refused("not an expansion id")
    return getPage(
      path = listOfNotNull(POKEMON, VERSION, language, "expansions", expansionId, "cards"),
      parameters = mapOf("include" to "prices"),
      page = page,
      serializer = ScrydexPokemonCard.serializer(),
    )
  }

  override suspend fun cards(language: String?, q: String?, orderBy: String?, page: Int) = getPage(
    path = listOfNotNull(POKEMON, VERSION, language, "cards"),
    parameters = mapOf("q" to q, "orderBy" to orderBy, "include" to "prices"),
    page = page,
    serializer = ScrydexPokemonCard.serializer(),
  )

  override suspend fun cardsById(
    ids: Collection<String>,
  ): Result<ScrydexResponse<ScrydexPage<ScrydexPokemonCard>>> {
    val distinct = ids.distinct()
    if (distinct.size !in 1..PAGE_SIZE) return refused("${distinct.size} card ids")
    if (!distinct.all { it.canBeId }) return refused("not a card id")
    // `id:(a OR b)` is a 500
    return cards(language = null, q = distinct.joinToString(" OR ") { "id:${it.asQueryValue()}" })
  }

  override suspend fun card(id: String): Result<ScrydexResponse<ScrydexPokemonCard>> {
    if (!id.canBeId) return refused("not a card id")
    return get(
      path = listOf(POKEMON, VERSION, "cards", id),
      parameters = mapOf("include" to "prices"),
      serializer = DataEnvelope.serializer(ScrydexPokemonCard.serializer()),
      transform = { it.data },
    )
  }

  override suspend fun usage(): Result<ScrydexResponse<ScrydexUsage>> = get(
    path = listOf("account", VERSION, "usage"),
    serializer = DataEnvelope.serializer(ScrydexUsage.serializer()),
    transform = { it.data },
  )

  private suspend fun <T> getPage(
    path: List<String>,
    page: Int,
    serializer: KSerializer<T>,
    parameters: Map<String, String?> = emptyMap(),
  ): Result<ScrydexResponse<ScrydexPage<T>>> {
    if (page < 1) return refused("page $page")
    return get(
      path = path,
      parameters = parameters + mapOf("page" to "$page", "page_size" to "$PAGE_SIZE"),
      serializer = PageEnvelope.serializer(serializer),
      transform = { ScrydexPage(it.data, page, it.pageSize, it.count ?: it.data.size, it.totalCount) },
    )
  }

  private suspend fun <E, T> get(
    path: List<String>,
    serializer: KSerializer<E>,
    parameters: Map<String, String?> = emptyMap(),
    transform: (E) -> T,
  ): Result<ScrydexResponse<T>> {
    val key = readKey() ?: return Result.failure(ScrydexException.NoKey())
    if (!key.canBeSent) return Result.failure(ScrydexException.NotAccepted(credits = null))

    return try {
      val response = client.get(baseUrl) {
        url {
          appendPathSegments(path)
          for ((name, value) in parameters) {
            // Encoded here because Ktor writes a space as "+", which was never tried. "%20" works.
            if (value != null) encodedParameters.append(name, value.encodeURLParameter())
          }
        }
        header(API_KEY_HEADER, key.apiKey)
        header(TEAM_ID_HEADER, key.teamId)
      }
      if (response.status == HttpStatusCode.OK) {
        response.read(serializer, transform)
      } else {
        Result.failure(response.failure(key))
      }
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Result.failure(e.withoutText())
    }
  }

  private suspend fun readKey(): ScrydexKey? = try {
    keySource.key()
  } catch (e: CancellationException) {
    throw e
  } catch (_: Exception) {
    null
  }

  private suspend fun <E, T> HttpResponse.read(
    serializer: KSerializer<E>,
    transform: (E) -> T,
  ): Result<ScrydexResponse<T>> {
    val text = bodyAsText()
    return try {
      val value = transform(ScrydexJson.decodeFromString(serializer, text))
      Result.success(ScrydexResponse(value, credits(), answeredAt()))
    } catch (_: SerializationException) {
      // The exception quotes the answer
      Result.failure(ScrydexException.Unreadable(credits()))
    }
  }

  private suspend fun HttpResponse.failure(key: ScrydexKey): ScrydexException = when (status) {
    HttpStatusCode.Unauthorized -> ScrydexException.NotAccepted(credits())
    HttpStatusCode.NotFound -> ScrydexException.NotFound(credits())
    HttpStatusCode.TooManyRequests -> ScrydexException.RateLimited(
      credits = credits(),
      limit = headers["x-ratelimit-limit"]?.toIntOrNull(),
      remaining = headers["x-ratelimit-remaining"]?.toIntOrNull(),
      reset = headers["x-ratelimit-reset"]?.toLongOrNull(),
    )
    else -> {
      val code = errorCode(bodyAsText())?.takeUnless { key.apiKey in it || key.teamId in it }
      if (status == HttpStatusCode.Forbidden && code == CREDIT_CAP_HIT) {
        ScrydexException.CreditCapReached(credits())
      } else {
        ScrydexException.Rejected(credits(), status.value, code)
      }
    }
  }

  /** `error` is a code, a text or an object with a `code`. A text is left out: only a code has no spaces. */
  private fun errorCode(body: String): String? {
    val json = try {
      ScrydexJson.parseToJsonElement(body) as? JsonObject
    } catch (_: SerializationException) {
      null
    }
    val error = json?.get("error")
    return listOf((error as? JsonObject)?.get("code"), json?.get("code"), error)
      .firstNotNullOfOrNull { element -> element.text?.takeIf(CODE::matches) }
  }

  private val JsonElement?.text: String? get() = (this as? JsonPrimitive)?.contentOrNull

  private fun HttpResponse.credits() = ScrydexCredits(
    cost = headers["x-credits-cost"]?.toIntOrNull(),
    remaining = headers["x-credits-remaining"]?.toIntOrNull(),
  )

  private fun HttpResponse.answeredAt(): Instant? = try {
    headers[HttpHeaders.Date]?.fromHttpToGmtDate()?.let { Instant.fromEpochMilliseconds(it.timestamp) }
  } catch (_: IllegalStateException) {
    null
  } catch (_: IllegalArgumentException) {
    null
  }

  private fun Exception.withoutText(): ScrydexException {
    val reason = this::class.simpleName ?: "Exception"
    return when (this) {
      // Ktor's and OkHttp's connect timeouts are a ConnectException too
      is UnknownHostException,
      is ConnectException,
      is NoRouteToHostException,
      is SSLHandshakeException,
      is SSLPeerUnverifiedException,
      -> ScrydexException.Unreachable(reason)
      else -> ScrydexException.NoAnswer(reason)
    }
  }
}

private fun <T> refused(reason: String): Result<T> = Result.failure(ScrydexException.Refused(reason))

/** Whether this can stand in a path and in a query, so that no credit is spent on a request that cannot work. */
private val String.canBeId: Boolean
  get() = any { it.isLetterOrDigit() } && none { it.isWhitespace() || it.isISOControl() || it in "\"*\\/" }

/** Ids were only tried without quotes, so only one with a character that `q` could read as syntax gets them. */
private fun String.asQueryValue(): String = if (PLAIN_ID.matches(this)) this else "\"$this\""

private val PLAIN_ID = Regex("""[\p{L}\p{N}][\p{L}\p{N}_.-]*""")
private val CODE = Regex("[A-Za-z0-9_]{1,64}")

private const val SCRYDEX_URL = "https://api.scrydex.com"
private const val POKEMON = "pokemon"
private const val VERSION = "v1"
private const val CREDIT_CAP_HIT = "CREDIT_CAP_HIT"
