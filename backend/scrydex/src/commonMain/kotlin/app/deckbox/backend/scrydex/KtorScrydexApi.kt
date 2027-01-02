package app.deckbox.backend.scrydex

import app.deckbox.backend.scrydex.ScrydexApi.Companion.PAGE_SIZE
import app.deckbox.backend.scrydex.dto.DataEnvelope
import app.deckbox.backend.scrydex.dto.PageEnvelope
import app.deckbox.backend.scrydex.dto.ScrydexExpansion
import app.deckbox.backend.scrydex.dto.ScrydexJson
import app.deckbox.backend.scrydex.dto.ScrydexPokemonCard
import app.deckbox.backend.scrydex.dto.ScrydexUsage
import io.ktor.client.HttpClient
import io.ktor.client.plugins.logging.LogLevel
import io.ktor.client.request.header
import io.ktor.client.request.prepareGet
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.appendPathSegments
import io.ktor.http.encodeURLParameter
import io.ktor.http.fromHttpToGmtDate
import kotlin.time.Instant
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.flow
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerializationException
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

  /**
   * @param log takes one line for each request and answer, in which the key and team id are hidden
   * @param baseUrl where the key is sent. Only a test gives another one, for a server on its own machine.
   * @param logsEverything whether [log] gets headers and bodies too. Only for tests.
   */
  constructor(
    keySource: ScrydexKeySource,
    baseUrl: String = SCRYDEX_URL,
    logsEverything: Boolean = false,
    log: (String) -> Unit = {},
  ) : this(
    keySource = keySource,
    baseUrl = baseUrl,
    createClient = { scrydexHttpClient(logLevel = if (logsEverything) LogLevel.ALL else LogLevel.INFO, log = log) },
  )

  private val client by lazy(createClient)

  override suspend fun expansions(language: String, page: Int) = getPage(
    path = listOf(POKEMON, VERSION, language, "expansions"),
    language = language,
    page = page,
    serializer = ScrydexExpansion.serializer(),
  )

  override fun expansionPages(language: String, firstPage: Int) = flow {
    var page: Int? = firstPage
    while (page != null) {
      val result = expansions(language, page)
      emit(result)
      page = result.getOrNull()?.value?.nextPage
    }
  }

  override suspend fun expansionCards(
    language: String,
    expansionId: String,
    page: Int,
  ): Result<ScrydexResponse<ScrydexPage<ScrydexPokemonCard>>> {
    if (!expansionId.canBeId) return refused("not an expansion id")
    return getPage(
      path = listOf(POKEMON, VERSION, language, "expansions", expansionId, "cards"),
      language = language,
      parameters = mapOf("include" to "prices"),
      page = page,
      serializer = ScrydexPokemonCard.serializer(),
    )
  }

  override suspend fun cards(
    language: String?,
    q: String?,
    orderBy: String?,
    page: Int,
  ): Result<ScrydexResponse<ScrydexPage<ScrydexPokemonCard>>> {
    if (q?.isBlank() == true) return refused("an empty query")
    if (orderBy?.isBlank() == true) return refused("an empty order")
    return getPage(
      path = listOfNotNull(POKEMON, VERSION, language, "cards"),
      language = language,
      parameters = mapOf("q" to q, "orderBy" to orderBy, "include" to "prices"),
      page = page,
      serializer = ScrydexPokemonCard.serializer(),
    )
  }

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

  override suspend fun usage(key: ScrydexKey?): Result<ScrydexResponse<ScrydexUsage>> = get(
    path = listOf("account", VERSION, "usage"),
    serializer = DataEnvelope.serializer(ScrydexUsage.serializer()),
    otherKey = key,
    transform = { it.data },
  )

  private suspend fun <T> getPage(
    path: List<String>,
    language: String?,
    page: Int,
    serializer: KSerializer<T>,
    parameters: Map<String, String?> = emptyMap(),
  ): Result<ScrydexResponse<ScrydexPage<T>>> {
    if (page < 1) return refused("page $page")
    if (language != null && !LANGUAGE.matches(language)) return refused("not a language")
    return get(
      path = path,
      parameters = parameters + mapOf("page" to "$page", "page_size" to "$PAGE_SIZE"),
      serializer = PageEnvelope.serializer(),
      transform = { it.toPage(page, serializer) },
    )
  }

  private suspend fun <E, T> get(
    path: List<String>,
    serializer: KSerializer<E>,
    parameters: Map<String, String?> = emptyMap(),
    otherKey: ScrydexKey? = null,
    transform: (E) -> T?,
  ): Result<ScrydexResponse<T>> {
    val key = otherKey ?: readKey() ?: return Result.failure(ScrydexException.NoKey())
    if (!key.canBeSent) return Result.failure(ScrydexException.NotAccepted(credits = null))

    return try {
      val statement = client.prepareGet(baseUrl) {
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
      // Not get(), which fails if the body breaks off, and then what the request cost is lost with the headers
      statement.execute { response ->
        if (response.status == HttpStatusCode.OK) {
          response.read(serializer, transform)
        } else {
          Result.failure(response.failure(key))
        }
      }
    } catch (e: Exception) {
      currentCoroutineContext().ensureActive()
      Result.failure(e.withoutText())
    }
  }

  private suspend fun readKey(): ScrydexKey? = try {
    keySource.key()
  } catch (_: Exception) {
    currentCoroutineContext().ensureActive()
    null
  }

  private suspend fun <E, T> HttpResponse.read(
    serializer: KSerializer<E>,
    transform: (E) -> T?,
  ): Result<ScrydexResponse<T>> {
    val credits = credits()
    val text = try {
      bodyAsText()
    } catch (e: Exception) {
      currentCoroutineContext().ensureActive()
      return Result.failure(ScrydexException.Incomplete(credits, e.className))
    }
    val value = try {
      transform(ScrydexJson.decodeFromString(serializer, text))
    } catch (_: SerializationException) {
      // The exception quotes the answer
      null
    }
    return if (value == null) {
      Result.failure(ScrydexException.Unreadable(credits))
    } else {
      Result.success(ScrydexResponse(value, credits, answeredAt()))
    }
  }

  /** Reads the body only where it says more than the status. */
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
      val texts = errorTexts()
      if (status == HttpStatusCode.Forbidden && texts.any { CREDIT_CAP_HIT in it }) {
        ScrydexException.CreditCapReached(credits())
      } else {
        val code = texts.firstOrNull { CODE.matches(it) && key.apiKey !in it && key.teamId !in it }
        ScrydexException.Rejected(credits(), status.value, code)
      }
    }
  }

  /**
   * Everything in an error's body that can name it, the likeliest place first: `error` is a code, a text or an object
   * with a `code`. Empty if the body did not arrive or is something else.
   */
  private suspend fun HttpResponse.errorTexts(): List<String> {
    val json = try {
      ScrydexJson.parseToJsonElement(bodyAsText()) as? JsonObject
    } catch (_: Exception) {
      currentCoroutineContext().ensureActive()
      null
    }
    val error = json?.get("error")
    return listOf(
      (error as? JsonObject)?.get("code"),
      json?.get("code"),
      error,
      (error as? JsonObject)?.get("message"),
      json?.get("message"),
    ).mapNotNull { (it as? JsonPrimitive)?.contentOrNull }
  }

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
    // OkHttp puts its own around it at a timeout, and coroutines can copy it
    val notSent = generateSequence<Throwable>(this) { it.cause }.take(MAX_CAUSES).firstNotNullOfOrNull {
      it as? NotSentException
    }
    return if (notSent != null) ScrydexException.Unreachable(notSent.reason) else ScrydexException.NoAnswer(className)
  }
}

private fun <T> refused(reason: String): Result<T> = Result.failure(ScrydexException.Refused(reason))

/** Whether this can stand in a path and in a query, so that no credit is spent on a request that cannot work. */
private val String.canBeId: Boolean
  get() = any { it.isLetterOrDigit() } && none { it.isWhitespace() || it.isISOControl() || it in "\"*\\/" }

/** Ids were only tried without quotes, so only one with a character that `q` could read as syntax gets them. */
private fun String.asQueryValue(): String = if (PLAIN_ID.matches(this)) this else "\"$this\""

private val PLAIN_ID = Regex("""[\p{L}\p{N}][\p{L}\p{N}_.-]*""")
private val LANGUAGE = Regex("[a-z]+")

/** With a letter, because a number only repeats the status. */
private val CODE = Regex("(?=.*[A-Za-z])[A-Za-z0-9_]{1,64}")

private const val SCRYDEX_URL = "https://api.scrydex.com"
private const val POKEMON = "pokemon"
private const val VERSION = "v1"
private const val MAX_CAUSES = 10
private const val CREDIT_CAP_HIT = "CREDIT_CAP_HIT"
