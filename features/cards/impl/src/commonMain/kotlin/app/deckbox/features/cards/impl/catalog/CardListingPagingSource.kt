package app.deckbox.features.cards.impl.catalog

import androidx.paging.PagingSource
import androidx.paging.PagingState
import app.deckbox.core.cards.Card
import app.deckbox.db.catalog.CatalogDao
import app.deckbox.db.catalog.ResultPage
import app.deckbox.db.catalog.ResultRequest
import app.deckbox.db.mapping.toCard
import kotlin.coroutines.cancellation.CancellationException

/**
 * Reads the stored pages of [request]. A key is the number of a page.
 *
 * - **A page that is not stored loads as empty, with nothing after it.** Paging then asks the mediator for it, which
 *   happens only when the user gets there. If the last stored page had no next key instead, Paging would ask as soon
 *   as that page was read, which in direct mode is a credit for cards nobody has scrolled to.
 * - **A reload starts at the first page and takes in every page that was loaded.** A reload of one page would leave a
 *   user at the end of the list waiting: the new page arrives behind an unchanged one, and a list that did not change
 *   does not ask for more.
 */
internal class CardListingPagingSource(
  private val dao: CatalogDao,
  private val request: ResultRequest,
) : PagingSource<Int, Card>() {

  /** The last page to load again. */
  override fun getRefreshKey(state: PagingState<Int, Card>): Int? {
    val last = state.pages.lastOrNull() ?: return null
    return last.nextKey?.minus(1) ?: ALL_STORED
  }

  override suspend fun load(params: LoadParams<Int>): LoadResult<Int, Card> = try {
    val key = params.key ?: FIRST_PAGE
    val pages = if (params is LoadParams.Refresh) {
      storedPages(through = key)
    } else {
      listOfNotNull(dao.resultPage(request, key))
    }
    LoadResult.Page(
      data = pages.flatMap { it.cards }.mapNotNull { it.toCard() },
      prevKey = null,
      nextKey = pages.lastOrNull()?.page?.next_page,
    )
  } catch (e: CancellationException) {
    throw e
  } catch (e: Exception) {
    LoadResult.Error(e)
  }

  private suspend fun storedPages(through: Int): List<ResultPage> = buildList {
    var next: Int? = FIRST_PAGE
    while (next != null && next <= through) {
      val page = dao.resultPage(request, next) ?: break
      add(page)
      next = page.page.next_page?.takeIf { it > page.page.page }
    }
  }
}

internal const val FIRST_PAGE = 1

private const val ALL_STORED = Int.MAX_VALUE
