package app.deckbox.db.catalog

import app.deckbox.core.cards.CardKey
import app.deckbox.core.cards.ExpansionKey
import app.deckbox.core.cards.Price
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
 * The stored expansions of a game and language.
 *
 * @property expansions newest first. Includes ones known only from a card, which are not `is_complete`.
 * @property fetchedAt when [CatalogDao.saveExpansions] last stored the list, or null if it never did
 */
data class ExpansionList(
  val expansions: List<Expansions>,
  val fetchedAt: Instant?,
)

/**
 * The prices of one variant, from a response that carries no cards.
 *
 * There is no way to say that raw prices are absent: a variant without them has nothing to store. Design 0001,
 * section 6.
 *
 * @property gradedPrices null when the response left them out, which keeps the stored ones
 */
data class VariantPrices(
  val card: CardKey,
  val variant: String,
  val rawPrices: List<Price.Raw>,
  val gradedPrices: List<Price.Graded>?,
  val fetchedAt: Instant,
  val refreshNotBefore: Instant?,
)

/**
 * One stored page of a [ResultRequest].
 *
 * @property cards in order, without those that an earlier page of the request has. Pages fetched at different times
 * can overlap.
 */
data class ResultPage(
  val page: Result_pages,
  val cards: List<CatalogCard>,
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

  fun observeExpansions(game: Game, language: String): Flow<ExpansionList>

  fun observeExpansion(key: ExpansionKey): Flow<Expansions?>

  suspend fun expansion(key: ExpansionKey): Expansions?

  /** Stores a response of the expansion list call. The rows are marked `is_complete`. */
  suspend fun saveExpansions(game: Game, language: String, expansions: List<Expansions>, fetchedAt: Instant)

  /** Stores a response of the single expansion call. The row is marked `is_complete`; the list is no newer for it. */
  suspend fun saveExpansion(expansion: Expansions)

  /**
   * The keys of the cards of each [saveCards] and [saveResultPage], once they are stored. Not those of [savePrices],
   * which changes nothing else of a card. A collector gets what is saved after it started.
   */
  val savedCards: Flow<List<CardKey>>

  /** The stored cards among [keys], in the order of [keys]. */
  fun observeCards(keys: List<CardKey>): Flow<List<CatalogCard>>

  /**
   * Stores cards and their variants, and removes stored variants that a card no longer has.
   *
   * Prices are written only where they are present and not older than the stored ones: a variant with null `raw_prices`
   * or `graded_prices` keeps the stored ones, and one whose `prices_fetched_at` is before the stored time keeps both
   * lists and their times. Everything else of the card is written either way. The headline price is that of the stored
   * variants, and not what [cards] say.
   *
   * @throws IllegalArgumentException if a variant has only one of `raw_prices` and `prices_fetched_at`
   */
  suspend fun saveCards(cards: List<CatalogCard>)

  /**
   * Replaces the prices of stored variants, and updates the headline price of their cards. Prices of a card or variant
   * that is not stored are dropped, and so are those fetched before the stored ones, as in [saveCards].
   */
  suspend fun savePrices(prices: List<VariantPrices>)

  /** The stored pages of [request], in order. */
  fun observeResultPages(request: ResultRequest): Flow<List<Result_pages>>

  /** The cards of every stored page of [request], in the order the API returned them. */
  fun observeResultCards(request: ResultRequest): Flow<List<CatalogCard>>

  /** Page [page] of [request], or null if it is not stored. */
  suspend fun resultPage(request: ResultRequest, page: Int): ResultPage?

  /**
   * Emits each time the stored pages of [request] or their cards may have changed, and not at the start. It listens
   * from the moment it is collected, before the collector first suspends.
   */
  fun resultChanges(request: ResultRequest): Flow<Unit>

  /**
   * Stores one page of [request] with its [cards], in order, in place of what that page held. See [saveCards].
   *
   * @param count as delivered
   * @param removeOthers whether to remove every other page of [request], in the same transaction. For a set that is
   * being fetched again from its first page.
   */
  suspend fun saveResultPage(
    request: ResultRequest,
    page: Int,
    count: Int,
    totalCount: Int,
    nextPage: Int?,
    fetchedAt: Instant,
    cards: List<CatalogCard>,
    removeOthers: Boolean = false,
  )

  /** Removes every page of [request]. The cards stay. */
  suspend fun deleteResultPages(request: ResultRequest)
}
