package app.deckbox.db.catalog

import app.deckbox.core.cards.CardKey
import app.deckbox.core.cards.ExpansionKey
import app.deckbox.core.games.Game
import kotlin.time.Instant
import kotlinx.coroutines.flow.Flow

/**
 * A card's rows.
 *
 * @property expansion when saving, the summary nested on the card, which is stored only if there is no row for that
 * expansion yet; when reading, the stored row
 * @property variants in order
 */
data class CatalogCard(
  val card: Cards,
  val expansion: Expansions,
  val variants: List<Card_variants>,
)

/**
 * What a set of result pages answers.
 *
 * @property request the canonical form of a search or an expansion-cards request
 */
data class ResultRequest(
  val game: Game,
  val language: String,
  val request: String,
)

/**
 * Reads and writes the catalog database. Design 0001, sections 5, 6 and 8.
 *
 * A row that does not decode is logged and absent from what is returned, so that the caller fetches it again. A card
 * is absent as a whole when its expansion or any of its variants is.
 *
 * Every write is one transaction and an upsert. None of them deletes a card.
 */
interface CatalogDao {

  /** The stored expansions, newest first. Includes ones known only from a card, which are not `is_complete`. */
  fun observeExpansions(game: Game, language: String): Flow<List<Expansions>>

  suspend fun expansion(key: ExpansionKey): Expansions?

  /** When [saveExpansions] last stored this list, or null if it never did. */
  suspend fun expansionsFetchedAt(game: Game, language: String): Instant?

  /** Stores a response of the expansions call. The rows are marked `is_complete`, and nothing else sets that. */
  suspend fun saveExpansions(game: Game, language: String, expansions: List<Expansions>, fetchedAt: Instant)

  /** The stored cards among [keys], in the order of [keys]. */
  fun observeCards(keys: List<CardKey>): Flow<List<CatalogCard>>

  /**
   * Stores cards and their variants, and removes stored variants that a card no longer has.
   *
   * Prices are written only where they are present: a variant with null `raw_prices` or `graded_prices` keeps the
   * stored ones. A card's headline price is written when any of its variants has raw prices.
   *
   * @throws IllegalArgumentException if a variant has only one of `raw_prices` and `prices_fetched_at`
   */
  suspend fun saveCards(cards: List<CatalogCard>)

  /** The stored pages of [request], in order. */
  fun observeResultPages(request: ResultRequest): Flow<List<Result_pages>>

  /** The cards of every stored page of [request], in the order the API returned them. */
  fun observeResultCards(request: ResultRequest): Flow<List<CatalogCard>>

  /**
   * Stores one page of [request] with its [cards], in order, in place of what that page held. See [saveCards].
   *
   * @param count as delivered
   */
  suspend fun saveResultPage(
    request: ResultRequest,
    page: Int,
    count: Int,
    totalCount: Int,
    nextPage: Int?,
    fetchedAt: Instant,
    cards: List<CatalogCard>,
  )

  /** Removes every page of [request]. The cards stay. */
  suspend fun deleteResultPages(request: ResultRequest)
}
