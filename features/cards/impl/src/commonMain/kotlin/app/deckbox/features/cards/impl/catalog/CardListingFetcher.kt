package app.deckbox.features.cards.impl.catalog

import app.deckbox.backend.contract.CardDto
import app.deckbox.backend.contract.PageDto
import app.deckbox.core.cards.CardKey
import app.deckbox.core.catalog.Freshness
import app.deckbox.core.catalog.askedByUser
import app.deckbox.core.time.FatherTime
import app.deckbox.core.time.nowInstant
import app.deckbox.db.catalog.CatalogDao
import app.deckbox.db.mapping.saveResultPage
import app.deckbox.features.cards.api.catalog.CardListing
import app.deckbox.network.catalog.CatalogApi
import kotlin.time.Duration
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

  /** Fetches [page] and stores it. The first page replaces every other, unless it [keepsOthers] and is not the last. */
  suspend fun fetch(page: Int, keepsOthers: Boolean = false): Result<PageDto<CardDto>> =
    request(page).onSuccess { response ->
      val removeOthers = page == FIRST_PAGE && (!keepsOthers || response.nextPage == null)
      dao.saveResultPage(request, response, fatherTime.nowInstant(), removeOthers)
    }

  /**
   * Fetches each stored page that is older than [window] again, or the first page if nothing is stored. A page stays
   * until its new one is there, so a failure midway loses nothing, and asking again goes on from there. Where old and
   * new pages meet, a card can be missing. Design 0005, amendment 4, A15.
   *
   * Stored pages are refreshed only for a user who has seen the cost, so those requests are [askedByUser]. The first
   * page of a listing that is not stored is also fetched when it is only opened, so that one is not.
   *
   * @return whether the listing has no page after these
   */
  suspend fun refreshStored(window: Duration): Result<Boolean> = oneAtATime {
    val stored = dao.observeResultPages(request).first().withoutGaps().associateBy { it.page }
    val now = fatherTime.nowInstant()
    var page = FIRST_PAGE
    while (page == FIRST_PAGE || page in stored) {
      val fresh = stored[page]?.takeUnless { Freshness(it.fetched_at, window).isStale(now) }
      val next = if (fresh != null) {
        fresh.next_page
      } else {
        val response = if (stored.isEmpty()) fetch(page) else askedByUser { fetch(page, keepsOthers = true) }
        response
          .getOrElse { return@oneAtATime Result.failure(it) }
          .nextPage
      }
      // Only forwards, so that a bad response cannot make this endless
      page = next?.takeIf { it > page } ?: return@oneAtATime Result.success(true)
    }
    Result.success(false)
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
