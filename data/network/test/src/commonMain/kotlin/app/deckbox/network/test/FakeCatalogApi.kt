package app.deckbox.network.test

import app.deckbox.backend.contract.CardBatchDto
import app.deckbox.backend.contract.CardDto
import app.deckbox.backend.contract.ConfigDto
import app.deckbox.backend.contract.ExpansionDto
import app.deckbox.backend.contract.PageDto
import app.deckbox.backend.contract.PricesDto
import app.deckbox.backend.contract.search.CardQuery
import app.deckbox.core.catalog.isAskedByUser
import app.deckbox.core.games.Game
import app.deckbox.network.catalog.CatalogApi
import app.deckbox.network.catalog.ChargedFailureException
import app.deckbox.network.catalog.ChargedFailures
import app.deckbox.network.catalog.RequestToken
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

/**
 * Answers each call with its `on...` handler, which can suspend to keep the call loading, and records it in [calls]
 * first. A call whose handler is not set throws instead of returning a failure, so that it cannot pass for a failure
 * the test asked for.
 *
 * With [remembersFailures] it is like direct mode with failures that were all charged.
 */
class FakeCatalogApi : CatalogApi, ChargedFailures {

  /** Every call in the order made, including those that fail or have no handler. */
  val calls = Calls()

  /**
   * Whether a call that failed gives its failure again, without a handler and without being in [calls], until that is
   * forgotten or the user asks.
   */
  var remembersFailures: Boolean = false
  private val failures = MutableStateFlow(emptyMap<RequestToken, ChargedFailureException>())

  /** What [forget] was called with. */
  val forgotten = mutableListOf<Throwable>()

  override fun forget(failure: Throwable) {
    forgotten += failure
    if (failure is ChargedFailureException) failures.update { it - failure.request }
  }

  var onGetConfig: suspend (Call.GetConfig) -> Result<ConfigDto> = ::notScripted
  override suspend fun getConfig(): Result<ConfigDto> = answer(Call.GetConfig, onGetConfig)

  var onGetExpansions: suspend (Call.GetExpansions) -> Result<List<ExpansionDto>> = ::notScripted
  override suspend fun getExpansions(game: Game, language: String): Result<List<ExpansionDto>> =
    answer(Call.GetExpansions(game, language), onGetExpansions)

  var onGetExpansion: suspend (Call.GetExpansion) -> Result<ExpansionDto> = ::notScripted
  override suspend fun getExpansion(game: Game, language: String, id: String): Result<ExpansionDto> =
    answer(Call.GetExpansion(game, language, id), onGetExpansion)

  var onGetExpansionCards: suspend (Call.GetExpansionCards) -> Result<PageDto<CardDto>> = ::notScripted
  override suspend fun getExpansionCards(
    game: Game,
    language: String,
    expansionId: String,
    page: Int,
  ): Result<PageDto<CardDto>> = answer(Call.GetExpansionCards(game, language, expansionId, page), onGetExpansionCards)

  var onGetExpansionPrices: suspend (Call.GetExpansionPrices) -> Result<PricesDto> = ::notScripted
  override suspend fun getExpansionPrices(game: Game, language: String, expansionId: String): Result<PricesDto> =
    answer(Call.GetExpansionPrices(game, language, expansionId), onGetExpansionPrices)

  var onGetCard: suspend (Call.GetCard) -> Result<CardDto> = ::notScripted
  override suspend fun getCard(game: Game, language: String, id: String): Result<CardDto> =
    answer(Call.GetCard(game, language, id), onGetCard)

  var onGetCards: suspend (Call.GetCards) -> Result<CardBatchDto> = ::notScripted
  override suspend fun getCards(game: Game, language: String, ids: List<String>): Result<CardBatchDto> =
    answer(Call.GetCards(game, language, ids), onGetCards)

  var onSearchCards: suspend (Call.SearchCards) -> Result<PageDto<CardDto>> = ::notScripted
  override suspend fun searchCards(game: Game, language: String, query: CardQuery): Result<PageDto<CardDto>> =
    answer(Call.SearchCards(game, language, query), onSearchCards)

  var onGetPrices: suspend (Call.GetPrices) -> Result<PricesDto> = ::notScripted
  override suspend fun getPrices(game: Game, language: String, ids: List<String>): Result<PricesDto> =
    answer(Call.GetPrices(game, language, ids), onGetPrices)

  private suspend fun <C : Call, T> answer(call: C, handler: suspend (C) -> Result<T>): Result<T> {
    if (isAskedByUser()) failures.update { it - call }
    failures.value[call]?.let { return Result.failure(it) }
    calls.record(call)
    val answer = handler(call)
    val error = answer.exceptionOrNull() as? Exception
    if (!remembersFailures || error == null) return answer
    val charged = ChargedFailureException(call, error)
    failures.update { it + (call to charged) }
    return Result.failure(charged)
  }

  private fun notScripted(call: Call): Nothing = error("FakeCatalogApi has no handler for $call")

  /** Safe to use from any thread, because a screen's lists make their calls on other threads than the test. */
  class Calls : AbstractList<Call>() {

    private val recorded = MutableStateFlow(emptyList<Call>())

    override val size: Int get() = recorded.value.size
    override fun get(index: Int): Call = recorded.value[index]
    override fun iterator(): Iterator<Call> = recorded.value.iterator()

    fun clear() {
      recorded.value = emptyList()
    }

    internal fun record(call: Call) = recorded.update { it + call }
  }

  /** A call to [CatalogApi] with its arguments. */
  sealed interface Call : RequestToken {
    data object GetConfig : Call
    data class GetExpansions(val game: Game, val language: String) : Call
    data class GetExpansion(val game: Game, val language: String, val id: String) : Call
    data class GetExpansionCards(
      val game: Game,
      val language: String,
      val expansionId: String,
      val page: Int,
    ) : Call
    data class GetExpansionPrices(val game: Game, val language: String, val expansionId: String) : Call
    data class GetCard(val game: Game, val language: String, val id: String) : Call
    data class GetCards(val game: Game, val language: String, val ids: List<String>) : Call
    data class SearchCards(val game: Game, val language: String, val query: CardQuery) : Call
    data class GetPrices(val game: Game, val language: String, val ids: List<String>) : Call
  }
}
