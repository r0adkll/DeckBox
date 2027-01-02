package app.deckbox.network.test

import app.deckbox.backend.contract.CardBatchDto
import app.deckbox.backend.contract.CardDto
import app.deckbox.backend.contract.ConfigDto
import app.deckbox.backend.contract.ExpansionDto
import app.deckbox.backend.contract.PageDto
import app.deckbox.backend.contract.PricesDto
import app.deckbox.backend.contract.search.CardQuery
import app.deckbox.core.games.Game
import app.deckbox.network.catalog.CatalogApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

/**
 * Answers each call with its `on...` handler, which can suspend to keep the call loading, and records it in [calls]
 * first. A call whose handler is not set throws instead of returning a failure, so that it cannot pass for a failure
 * the test asked for.
 */
class FakeCatalogApi : CatalogApi {

  /** Every call in the order made, including those that fail or have no handler. */
  val calls = Calls()

  var onGetConfig: suspend (Call.GetConfig) -> Result<ConfigDto> = ::notScripted
  override suspend fun getConfig(): Result<ConfigDto> = onGetConfig(record(Call.GetConfig))

  var onGetExpansions: suspend (Call.GetExpansions) -> Result<List<ExpansionDto>> = ::notScripted
  override suspend fun getExpansions(game: Game, language: String): Result<List<ExpansionDto>> =
    onGetExpansions(record(Call.GetExpansions(game, language)))

  var onGetExpansion: suspend (Call.GetExpansion) -> Result<ExpansionDto> = ::notScripted
  override suspend fun getExpansion(game: Game, language: String, id: String): Result<ExpansionDto> =
    onGetExpansion(record(Call.GetExpansion(game, language, id)))

  var onGetExpansionCards: suspend (Call.GetExpansionCards) -> Result<PageDto<CardDto>> = ::notScripted
  override suspend fun getExpansionCards(
    game: Game,
    language: String,
    expansionId: String,
    page: Int,
  ): Result<PageDto<CardDto>> = onGetExpansionCards(record(Call.GetExpansionCards(game, language, expansionId, page)))

  var onGetExpansionPrices: suspend (Call.GetExpansionPrices) -> Result<PricesDto> = ::notScripted
  override suspend fun getExpansionPrices(game: Game, language: String, expansionId: String): Result<PricesDto> =
    onGetExpansionPrices(record(Call.GetExpansionPrices(game, language, expansionId)))

  var onGetCard: suspend (Call.GetCard) -> Result<CardDto> = ::notScripted
  override suspend fun getCard(game: Game, language: String, id: String): Result<CardDto> =
    onGetCard(record(Call.GetCard(game, language, id)))

  var onGetCards: suspend (Call.GetCards) -> Result<CardBatchDto> = ::notScripted
  override suspend fun getCards(game: Game, language: String, ids: List<String>): Result<CardBatchDto> =
    onGetCards(record(Call.GetCards(game, language, ids)))

  var onSearchCards: suspend (Call.SearchCards) -> Result<PageDto<CardDto>> = ::notScripted
  override suspend fun searchCards(game: Game, language: String, query: CardQuery): Result<PageDto<CardDto>> =
    onSearchCards(record(Call.SearchCards(game, language, query)))

  var onGetPrices: suspend (Call.GetPrices) -> Result<PricesDto> = ::notScripted
  override suspend fun getPrices(game: Game, language: String, ids: List<String>): Result<PricesDto> =
    onGetPrices(record(Call.GetPrices(game, language, ids)))

  private fun <C : Call> record(call: C): C = call.also(calls::record)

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
  sealed interface Call {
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
