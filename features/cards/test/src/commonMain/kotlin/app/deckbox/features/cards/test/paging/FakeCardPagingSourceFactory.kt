package app.deckbox.features.cards.test.paging

import androidx.paging.PagingSource
import androidx.paging.PagingState
import app.deckbox.core.model.Card
import app.deckbox.features.cards.api.model.CardQuery
import app.deckbox.features.cards.api.paging.CardPagingSourceFactory

/**
 * Creates paging sources with a single, empty page, and records what they were created for.
 */
class FakeCardPagingSourceFactory : CardPagingSourceFactory {

  val queries = mutableListOf<CardQuery>()
  override fun create(query: CardQuery): PagingSource<Int, Card> {
    queries += query
    return EmptyCardPagingSource()
  }
}

@Suppress("CAST_NEVER_SUCCEEDS", "UNCHECKED_CAST", "USELESS_CAST", "KotlinRedundantDiagnosticSuppress")
private class EmptyCardPagingSource : PagingSource<Int, Card>() {

  override fun getRefreshKey(state: PagingState<Int, Card>): Int? = null

  override suspend fun load(params: LoadParams<Int>): LoadResult<Int, Card> {
    return LoadResult.Page<Int, Card>(
      data = emptyList(),
      prevKey = null,
      nextKey = null,
    ) as LoadResult<Int, Card>
  }
}
