package app.deckbox.features.cards.impl.catalog

import app.deckbox.backend.contract.CardDto
import app.deckbox.backend.contract.PageDto
import app.deckbox.core.cards.CardKey
import app.deckbox.core.time.FatherTime
import app.deckbox.core.time.nowInstant
import app.deckbox.db.catalog.CatalogDao
import app.deckbox.db.mapping.saveResultPage
import app.deckbox.features.cards.api.catalog.CardListing
import app.deckbox.network.catalog.CatalogApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Fetches pages of [listing] into the catalog database.
 *
 * @param nextPages shared by everything that fetches the next page of this listing
 */
internal class CardListingFetcher(
  private val listing: CardListing,
  private val api: CatalogApi,
  private val dao: CatalogDao,
  private val fatherTime: FatherTime,
  private val nextPages: Mutex,
) {

  private val request = listing.toResultRequest()

  /**
   * For deciding which page is next and fetching it. A list and the pager opened from it can both want the same page,
   * and the second has to see that the first has stored it.
   */
  suspend fun <T> oneAtATime(block: suspend () -> T): T = nextPages.withLock { block() }

  /** Fetches [page] and stores it. The first page replaces every other. */
  suspend fun fetch(page: Int): Result<PageDto<CardDto>> = request(page).onSuccess { response ->
    dao.saveResultPage(request, response, fatherTime.nowInstant(), removeOthers = page == FIRST_PAGE)
  }

  /** See [fetchNextPage][app.deckbox.features.cards.api.catalog.CatalogCardRepository.fetchNextPage]. */
  suspend fun fetchNext(after: CardKey?): Result<Unit> = oneAtATime {
    val stored = dao.observeResultPages(request).first().withoutGaps()
    val next = if (stored.isEmpty()) FIRST_PAGE else stored.last().next_page
    if (next == null || dao.listedCards(request, stored).lastOrNull()?.key != after) {
      Result.success(Unit)
    } else {
      fetch(next).map { }
    }
  }

  private suspend fun request(page: Int): Result<PageDto<CardDto>> = when (listing) {
    is CardListing.OfExpansion -> with(listing.expansion) { api.getExpansionCards(game, language, id, page) }
    is CardListing.Search -> api.searchCards(listing.game, listing.language, listing.query.copy(page = page))
  }
}
