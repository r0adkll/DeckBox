package app.deckbox.features.cards.impl.catalog

import androidx.paging.ExperimentalPagingApi
import androidx.paging.LoadType
import androidx.paging.PagingState
import androidx.paging.RemoteMediator
import app.deckbox.core.cards.Card
import app.deckbox.core.catalog.CatalogMode
import app.deckbox.core.time.FatherTime
import app.deckbox.core.time.nowInstant
import app.deckbox.db.catalog.CatalogDao
import app.deckbox.features.cards.api.catalog.CardListing
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.flow.first

/**
 * Fetches the pages of [listing] into the catalog database.
 *
 * A stale listing is fetched again from its first page when it is opened, in backend mode only. Design 0001, section 8.
 * The pages after it follow when the user scrolls to them. In direct mode only the user refreshes a listing, and has
 * seen what all its stored pages cost, so that fetches all of them.
 */
@OptIn(ExperimentalPagingApi::class)
internal class CardListingRemoteMediator(
  private val listing: CardListing,
  private val fetcher: CardListingFetcher,
  private val dao: CatalogDao,
  private val mode: CatalogMode,
  private val fatherTime: FatherTime,
) : RemoteMediator<Int, Card>() {

  private val request = listing.toResultRequest()

  /** Reported once, so that a retry makes the request. */
  private var initializeError: Exception? = null

  /**
   * An exception here would end the flow of pages, because Paging has no error result for it. The refresh that follows
   * reports it instead, without a request: what that brought could not be stored either.
   */
  override suspend fun initialize(): InitializeAction = try {
    val stored = dao.observeResultPages(request).first().toStoredListing(listing.window(mode))
    if (stored == null || mode.refetches(stored.freshness, fatherTime.nowInstant())) {
      InitializeAction.LAUNCH_INITIAL_REFRESH
    } else {
      InitializeAction.SKIP_INITIAL_REFRESH
    }
  } catch (e: CancellationException) {
    throw e
  } catch (e: Exception) {
    initializeError = e
    InitializeAction.LAUNCH_INITIAL_REFRESH
  }

  override suspend fun load(loadType: LoadType, state: PagingState<Int, Card>): MediatorResult = try {
    when (loadType) {
      LoadType.REFRESH -> initializeError?.let { MediatorResult.Error(it) }?.also { initializeError = null }
        ?: refresh()
      LoadType.PREPEND -> MediatorResult.Success(endOfPaginationReached = true)
      LoadType.APPEND -> append(state)
    }
  } catch (e: CancellationException) {
    throw e
  } catch (e: Exception) {
    MediatorResult.Error(e)
  }

  /**
   * Fetches the page that [state] ran out at.
   *
   * Paging keeps a request it made of an empty list until the first page has been fetched, and sends it then. By that
   * time the page it lacked is stored, and answering with another would spend a request nobody scrolled for. The stored
   * page has already made Paging read again, and that reading asks for itself.
   */
  private suspend fun append(state: PagingState<Int, Card>): MediatorResult = fetcher.oneAtATime {
    val last = dao.observeResultPages(request).first().withoutGaps().lastOrNull()
    val next = if (last == null) FIRST_PAGE else last.next_page
    val lacking = state.pages.mapNotNull { it.nextKey }.lastOrNull() ?: FIRST_PAGE
    when (next) {
      null -> MediatorResult.Success(endOfPaginationReached = true)
      lacking -> fetch(next)
      else -> MediatorResult.Success(endOfPaginationReached = false)
    }
  }

  private suspend fun refresh(): MediatorResult = when (mode) {
    CatalogMode.Backend -> fetch(FIRST_PAGE)
    CatalogMode.Direct -> fetcher.refreshStored(listing.window(mode)).fold(
      onSuccess = { isEnd -> MediatorResult.Success(endOfPaginationReached = isEnd) },
      onFailure = { MediatorResult.Error(it) },
    )
  }

  private suspend fun fetch(page: Int): MediatorResult = fetcher.fetch(page).fold(
    onSuccess = { response -> MediatorResult.Success(endOfPaginationReached = response.nextPage == null) },
    onFailure = { MediatorResult.Error(it) },
  )
}
