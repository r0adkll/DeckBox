package app.deckbox.features.cards.api.catalog

import androidx.paging.PagingData
import app.deckbox.core.cards.Card
import app.deckbox.core.cards.CardKey
import app.deckbox.core.cards.ExpansionKey
import app.deckbox.core.catalog.CatalogMode
import app.deckbox.core.catalog.askedByUser
import app.deckbox.core.pricing.PriceRefresh
import kotlinx.coroutines.flow.Flow

/**
 * The cards of every game and their prices, from the catalog database. Design 0001, sections 6 and 8. Nothing uses it
 * until the switch-over (#440).
 *
 * What is stored is shown at once, however old. [observeCard] and [pageCards] fetch what is not stored. Behind stale
 * stored data they fetch again in [CatalogMode.Backend] and never in [CatalogMode.Direct], where every request spends
 * the user's credits and a screen offers a refresh instead.
 *
 * A request that fails gives its own error, unchanged, and leaves what is stored as it was. In direct mode a failure
 * that was paid for is given again without a request. A call that the user made with a tap has to be [askedByUser] to be
 * sent all the same. A refresh of a stored listing through Paging always is.
 */
interface CatalogCardRepository {

  /**
   * One card, for its own screen. Prices that were never fetched count as not stored.
   *
   * The flow fails if there is no stored card to show. A failed fetch behind a stored card is silent. To show several
   * cards, use [observeCards]: this makes a request for each.
   */
  fun observeCard(key: CardKey): Flow<StoredCard>

  /**
   * The keys of cards that were just fetched, by any request that returns whole cards. A collector gets what is fetched
   * after it started.
   */
  val fetchedCards: Flow<List<CardKey>>

  /**
   * The stored cards among [keys], in that order. Never makes a request: a card that is not stored is absent until
   * [refresh] fetches it.
   */
  fun observeCards(keys: List<CardKey>): Flow<List<StoredCard>>

  /**
   * Fetches [keys] however fresh they are, with one request for every 100 cards of a game and language. After a failed
   * request no more are sent, and the cards of earlier ones stay stored. An unknown card is not a failure. It is carried
   * out even if the caller is cancelled, so that asking again does not spend a request twice.
   *
   * @param withPrices whether graded prices are wanted too. Raw prices always come along. Up to 100 cards that are
   * stored and not stale are refreshed with a request for prices alone, which has both; any others with one for whole
   * cards, which has raw prices only. A card that the last response called unknown does not count as one of the others.
   */
  suspend fun refresh(keys: List<CardKey>, withPrices: Boolean): Result<Unit>

  /**
   * Those of [keys] that the last response about them called missing. A later response with the card takes it out, and
   * so does a restart of the app. Never makes a request. Design 0004, section 3 ("Cards reported missing").
   */
  fun observeMissing(keys: List<CardKey>): Flow<Set<CardKey>>

  /**
   * Whether the prices of [keys] want a refresh, judged when what is stored of them changes. Never makes a request.
   *
   * A card in [observeMissing] wants none, so it does not cost a request again and again.
   */
  fun observePriceRefresh(keys: List<CardKey>): Flow<PriceRefresh>

  /**
   * Fetches the prices of those of [keys] that want it, as [observePriceRefresh] says, together, as [refresh] does. If
   * there are none it makes no request. In direct mode call it only when the user asked.
   *
   * One runs at a time. A second for the same cards waits, and then finds nothing left to fetch. It is carried out even
   * if the caller is cancelled, so that asking again does not spend a request twice.
   */
  suspend fun refreshPrices(keys: List<CardKey>): Result<Unit>

  /**
   * The cards of [listing], a page of 100 at a time, as the user scrolls.
   *
   * A refresh through Paging, such as `LazyPagingItems.refresh()`, fetches the listing again from its first page
   * however fresh it is. The old pages are replaced only when that succeeds.
   *
   * The flow is cold, and each collector makes its own requests. Share it with `cachedIn` in the scope of the screen,
   * so that collecting it again does not spend a request twice.
   */
  fun pageCards(listing: CardListing): Flow<PagingData<Card>>

  /** What is stored of [listing], or null while nothing is. Never makes a request. */
  fun observeListing(listing: CardListing): Flow<StoredListing?>

  /**
   * The cards of the stored pages of [listing], in order, or null while nothing of it is stored. Never makes a request:
   * [fetchNextPage] adds to them, and so does [pageCards].
   */
  fun observeListedCards(listing: CardListing): Flow<List<Card>?>

  /**
   * Fetches the page that follows what [observeListedCards] gives. In direct mode that spends a credit, so call it only
   * when the user gets there.
   *
   * It makes no request if the listing has no more pages, or if [after] is no longer the last card because another page
   * was stored in the meantime. It is carried out even if the caller is cancelled, so that asking again does not spend
   * a request twice.
   *
   * @param after the last card the caller has of the listing, or null if it has none
   */
  suspend fun fetchNextPage(listing: CardListing, after: CardKey?): Result<Unit>

  /** Fetches raw and graded prices for the stored cards of [expansion], with one call. */
  suspend fun refreshExpansionPrices(expansion: ExpansionKey): Result<Unit>
}
