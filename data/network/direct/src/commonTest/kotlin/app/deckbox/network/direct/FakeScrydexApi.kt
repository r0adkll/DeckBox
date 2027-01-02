package app.deckbox.network.direct

import app.deckbox.backend.scrydex.ScrydexApi
import app.deckbox.backend.scrydex.ScrydexCredits
import app.deckbox.backend.scrydex.ScrydexKey
import app.deckbox.backend.scrydex.ScrydexPage
import app.deckbox.backend.scrydex.ScrydexResponse
import app.deckbox.backend.scrydex.dto.ScrydexExpansion
import app.deckbox.backend.scrydex.dto.ScrydexPokemonCard
import app.deckbox.backend.scrydex.dto.ScrydexUsage
import kotlin.time.Instant
import kotlinx.coroutines.flow.Flow

/**
 * Answers every request with [answer], which can suspend, and records it in [sent] first, as a text such as
 * `expansions en 2`. Thread-safe only as far as its tests need.
 */
internal class FakeScrydexApi : ScrydexApi {

  val sent = mutableListOf<String>()
  val checkedKeys = mutableListOf<ScrydexKey?>()

  /** Gets the recorded text. An answer of the wrong type is a `ClassCastException` in the test. */
  var answer: suspend (String) -> Result<ScrydexResponse<*>> = { error("FakeScrydexApi has no answer for $it") }

  override suspend fun expansions(language: String, page: Int): Result<ScrydexResponse<ScrydexPage<ScrydexExpansion>>> =
    send("expansions $language $page")

  override fun expansionPages(
    language: String,
    firstPage: Int,
  ): Flow<Result<ScrydexResponse<ScrydexPage<ScrydexExpansion>>>> = error("It sends requests that are not reserved")

  override suspend fun expansionCards(
    language: String,
    expansionId: String,
    page: Int,
  ): Result<ScrydexResponse<ScrydexPage<ScrydexPokemonCard>>> = send("cards of $language $expansionId $page")

  override suspend fun cards(
    language: String?,
    q: String?,
    orderBy: String?,
    page: Int,
  ): Result<ScrydexResponse<ScrydexPage<ScrydexPokemonCard>>> = send("search $language [$q] [$orderBy] $page")

  override suspend fun cardsById(
    ids: Collection<String>,
  ): Result<ScrydexResponse<ScrydexPage<ScrydexPokemonCard>>> = send("cards ${ids.joinToString()}")

  override suspend fun card(id: String): Result<ScrydexResponse<ScrydexPokemonCard>> = send("card $id")

  override suspend fun usage(key: ScrydexKey?): Result<ScrydexResponse<ScrydexUsage>> {
    checkedKeys += key
    return send("usage")
  }

  @Suppress("UNCHECKED_CAST")
  private suspend fun <T> send(request: String): Result<ScrydexResponse<T>> {
    sent += request
    return answer(request) as Result<ScrydexResponse<T>>
  }
}

/** When the made-up answers were sent, by the server's clock. */
internal val AnsweredAt: Instant = Instant.parse("2001-02-03T04:05:06Z")

internal fun <T> answerOf(
  value: T,
  cost: Int? = 1,
  at: Instant? = AnsweredAt,
): Result<ScrydexResponse<T>> = Result.success(ScrydexResponse(value, ScrydexCredits(cost, remaining = null), at))
