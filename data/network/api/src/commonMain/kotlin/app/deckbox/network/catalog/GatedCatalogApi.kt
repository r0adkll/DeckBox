package app.deckbox.network.catalog

import app.deckbox.backend.contract.CardBatchDto
import app.deckbox.backend.contract.CardDto
import app.deckbox.backend.contract.ConfigDto
import app.deckbox.backend.contract.ExpansionDto
import app.deckbox.backend.contract.PageDto
import app.deckbox.backend.contract.PricesDto
import app.deckbox.backend.contract.search.CardQuery
import app.deckbox.core.catalog.CatalogAccess
import app.deckbox.core.catalog.CatalogConnection
import app.deckbox.core.games.Game
import app.deckbox.network.direct.DailyCreditLimitReachedException

/**
 * Passes calls on to [api] only while [connection] allows it, so that no screen or repository can send a request at any
 * other time. Otherwise a call fails with the reason.
 */
class GatedCatalogApi(
  private val api: CatalogApi,
  private val connection: CatalogConnection,
) : CatalogApi {

  override suspend fun getConfig(): Result<ConfigDto> = ifAllowed { getConfig() }

  override suspend fun getExpansions(game: Game, language: String): Result<List<ExpansionDto>> =
    ifAllowed { getExpansions(game, language) }

  override suspend fun getExpansion(game: Game, language: String, id: String): Result<ExpansionDto> =
    ifAllowed { getExpansion(game, language, id) }

  override suspend fun getExpansionCards(
    game: Game,
    language: String,
    expansionId: String,
    page: Int,
  ): Result<PageDto<CardDto>> = ifAllowed { getExpansionCards(game, language, expansionId, page) }

  override suspend fun getExpansionPrices(game: Game, language: String, expansionId: String): Result<PricesDto> =
    ifAllowed { getExpansionPrices(game, language, expansionId) }

  override suspend fun getCard(game: Game, language: String, id: String): Result<CardDto> =
    ifAllowed { getCard(game, language, id) }

  override suspend fun getCards(game: Game, language: String, ids: List<String>): Result<CardBatchDto> =
    ifAllowed { getCards(game, language, ids) }

  override suspend fun searchCards(game: Game, language: String, query: CardQuery): Result<PageDto<CardDto>> =
    ifAllowed { searchCards(game, language, query) }

  override suspend fun getPrices(game: Game, language: String, ids: List<String>): Result<PricesDto> =
    ifAllowed { getPrices(game, language, ids) }

  private suspend fun <T> ifAllowed(call: suspend CatalogApi.() -> Result<T>): Result<T> = when (connection.access) {
    CatalogAccess.Allowed -> api.call()
    CatalogAccess.NotInBuild -> Result.failure(CatalogUnavailableException())
    CatalogAccess.NoKey -> Result.failure(NoScrydexKeyException())
    CatalogAccess.LimitReached -> Result.failure(DailyCreditLimitReachedException())
  }
}

/** This build has nowhere to get card data from. */
class CatalogUnavailableException : Exception("There is no catalog connection in this build")

/** There is no Scrydex key to send a request with. */
class NoScrydexKeyException : Exception("There is no Scrydex key")
