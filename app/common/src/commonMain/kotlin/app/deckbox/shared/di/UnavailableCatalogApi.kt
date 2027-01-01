package app.deckbox.shared.di

import app.deckbox.backend.contract.CardBatchDto
import app.deckbox.backend.contract.CardDto
import app.deckbox.backend.contract.ConfigDto
import app.deckbox.backend.contract.ExpansionDto
import app.deckbox.backend.contract.PageDto
import app.deckbox.backend.contract.PricesDto
import app.deckbox.backend.contract.search.CardQuery
import app.deckbox.core.games.Game
import app.deckbox.network.catalog.CatalogApi

/** The [CatalogApi] of a release build while there is nothing to connect to. Every call is a failure. */
internal object UnavailableCatalogApi : CatalogApi {

  override suspend fun getConfig(): Result<ConfigDto> = unavailable()

  override suspend fun getExpansions(game: Game, language: String): Result<List<ExpansionDto>> = unavailable()

  override suspend fun getExpansion(game: Game, language: String, id: String): Result<ExpansionDto> = unavailable()

  override suspend fun getExpansionCards(
    game: Game,
    language: String,
    expansionId: String,
    page: Int,
  ): Result<PageDto<CardDto>> = unavailable()

  override suspend fun getExpansionPrices(game: Game, language: String, expansionId: String): Result<PricesDto> =
    unavailable()

  override suspend fun getCard(game: Game, language: String, id: String): Result<CardDto> = unavailable()

  override suspend fun getCards(game: Game, language: String, ids: List<String>): Result<CardBatchDto> = unavailable()

  override suspend fun searchCards(game: Game, language: String, query: CardQuery): Result<PageDto<CardDto>> =
    unavailable()

  override suspend fun getPrices(game: Game, language: String, ids: List<String>): Result<PricesDto> = unavailable()

  private fun <T> unavailable(): Result<T> = Result.failure(CatalogUnavailableException())
}

/** This build has nowhere to get card data from. */
class CatalogUnavailableException : Exception("There is no catalog connection in this build")
