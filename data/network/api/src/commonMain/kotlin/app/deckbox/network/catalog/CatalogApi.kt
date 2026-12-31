package app.deckbox.network.catalog

import app.deckbox.backend.contract.CardBatchDto
import app.deckbox.backend.contract.CardDto
import app.deckbox.backend.contract.ConfigDto
import app.deckbox.backend.contract.ExpansionDto
import app.deckbox.backend.contract.PageDto
import app.deckbox.backend.contract.PricesDto
import app.deckbox.backend.contract.search.CardQuery
import app.deckbox.core.games.Game

/**
 * The app's one way to reach catalog data, whether from the backend or from Scrydex in direct mode. Design 0002,
 * "Client side" and "Direct mode".
 *
 * Every call but [getConfig] is for one game and language. The language is a lower-case code such as `en` or `ja`, and
 * `en` for a game that has no others. Ids are Scrydex's, looked up within that game and language.
 *
 * A call that cannot answer returns a failure. Cancellation is thrown, not returned.
 */
interface CatalogApi {

  /** The games, languages and price capabilities on offer. */
  suspend fun getConfig(): Result<ConfigDto>

  /** Every expansion, unpaged. */
  suspend fun getExpansions(game: Game, language: String): Result<List<ExpansionDto>>

  /** One expansion. An unknown id is a failure. */
  suspend fun getExpansion(game: Game, language: String, id: String): Result<ExpansionDto>

  /**
   * A page of an expansion's cards, with raw prices only.
   *
   * @param page counted from 1; one past the end is an empty page
   */
  suspend fun getExpansionCards(
    game: Game,
    language: String,
    expansionId: String,
    page: Int,
  ): Result<PageDto<CardDto>>

  /** Raw and graded prices for every card in an expansion. */
  suspend fun getExpansionPrices(game: Game, language: String, expansionId: String): Result<PricesDto>

  /** One card, with raw and graded prices. An unknown id is a failure. */
  suspend fun getCard(game: Game, language: String, id: String): Result<CardDto>

  /**
   * Several cards, with raw prices only. Unknown ids are listed in [CardBatchDto.missing].
   *
   * @param ids at most 100
   */
  suspend fun getCards(game: Game, language: String, ids: List<String>): Result<CardBatchDto>

  /** The page of matches that [CardQuery.page] names, with raw prices only. */
  suspend fun searchCards(game: Game, language: String, query: CardQuery): Result<PageDto<CardDto>>

  /**
   * Raw and graded prices for several cards. Unknown ids are listed in [PricesDto.missing].
   *
   * @param ids card ids, at most 100
   */
  suspend fun getPrices(game: Game, language: String, ids: List<String>): Result<PricesDto>
}
