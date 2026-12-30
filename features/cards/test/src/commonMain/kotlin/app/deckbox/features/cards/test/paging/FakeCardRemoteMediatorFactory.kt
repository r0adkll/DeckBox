package app.deckbox.features.cards.test.paging

import androidx.paging.ExperimentalPagingApi
import androidx.paging.LoadType
import androidx.paging.PagingState
import app.deckbox.core.model.Card
import app.deckbox.features.cards.api.model.CardQuery
import app.deckbox.features.cards.api.paging.CardRemoteMediator
import app.deckbox.features.cards.api.paging.CardRemoteMediatorFactory

/**
 * Creates mediators that have nothing to load, and records what they were created for.
 */
class FakeCardRemoteMediatorFactory : CardRemoteMediatorFactory {

  val queries = mutableListOf<CardQuery>()
  override fun create(query: CardQuery): CardRemoteMediator {
    queries += query
    return EmptyCardRemoteMediator()
  }
}

@OptIn(ExperimentalPagingApi::class)
@Suppress("CAST_NEVER_SUCCEEDS", "UNCHECKED_CAST", "USELESS_CAST", "KotlinRedundantDiagnosticSuppress")
private class EmptyCardRemoteMediator : CardRemoteMediator() {

  override suspend fun load(loadType: LoadType, state: PagingState<Int, Card>): MediatorResult {
    return MediatorResult.Success(endOfPaginationReached = true) as MediatorResult
  }
}
