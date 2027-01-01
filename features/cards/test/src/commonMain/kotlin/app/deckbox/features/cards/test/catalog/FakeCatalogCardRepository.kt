package app.deckbox.features.cards.test.catalog

import androidx.paging.PagingData
import app.deckbox.core.cards.Card
import app.deckbox.core.cards.CardKey
import app.deckbox.core.cards.ExpansionKey
import app.deckbox.core.pricing.PriceRefresh
import app.deckbox.features.cards.api.catalog.CardListing
import app.deckbox.features.cards.api.catalog.CatalogCardRepository
import app.deckbox.features.cards.api.catalog.StoredCard
import app.deckbox.features.cards.api.catalog.StoredListing
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map

/**
 * Serves what a test sets, and records what was asked for. A refresh changes nothing by itself: a test that wants new
 * values sets them in the handler.
 */
class FakeCatalogCardRepository : CatalogCardRepository {

  /** Null until a test sets it, so that nothing is emitted. A failure is thrown to the collector. */
  val card = MutableStateFlow<Result<StoredCard>?>(null)
  val observedCards = mutableListOf<CardKey>()
  override fun observeCard(key: CardKey): Flow<StoredCard> {
    observedCards += key
    return card.filterNotNull().map { it.getOrThrow() }
  }

  /** Emits only what a test emits. */
  override val fetchedCards = MutableSharedFlow<List<CardKey>>()

  /** The stored cards, of which [observeCards] serves those asked for. */
  val storedCards = MutableStateFlow<List<StoredCard>>(emptyList())
  override fun observeCards(keys: List<CardKey>): Flow<List<StoredCard>> = storedCards.map { stored ->
    val byKey = stored.associateBy { it.card.key }
    keys.distinct().mapNotNull(byKey::get)
  }

  var onRefresh: suspend (Refresh) -> Result<Unit> = { Result.success(Unit) }
  val refreshes = mutableListOf<Refresh>()
  override suspend fun refresh(keys: List<CardKey>, withPrices: Boolean): Result<Unit> {
    val refresh = Refresh(keys, withPrices)
    refreshes += refresh
    return onRefresh(refresh)
  }

  /** The cards reported missing, of which [observeMissing] serves those asked for. */
  val missingCards = MutableStateFlow<Set<CardKey>>(emptySet())
  override fun observeMissing(keys: List<CardKey>): Flow<Set<CardKey>> = missingCards.map { it intersect keys.toSet() }

  /** Whatever cards are asked for. */
  val priceRefresh = MutableStateFlow<PriceRefresh>(PriceRefresh.None)
  override fun observePriceRefresh(keys: List<CardKey>): Flow<PriceRefresh> = priceRefresh

  var onRefreshPrices: suspend (List<CardKey>) -> Result<Unit> = { Result.success(Unit) }

  /** The cards of each [refreshPrices], whatever [priceRefresh] says. */
  val priceRefreshes = mutableListOf<List<CardKey>>()
  override suspend fun refreshPrices(keys: List<CardKey>): Result<Unit> {
    priceRefreshes += keys
    return onRefreshPrices(keys)
  }

  /** The cards of every listing, on one page. */
  val listedCards = MutableStateFlow<List<Card>>(emptyList())
  val pagedListings = mutableListOf<CardListing>()
  override fun pageCards(listing: CardListing): Flow<PagingData<Card>> {
    pagedListings += listing
    return listedCards.map { PagingData.from(it) }
  }

  val listing = MutableStateFlow<StoredListing?>(null)
  override fun observeListing(listing: CardListing): Flow<StoredListing?> = this.listing

  /** The cards stored of every listing, and null while there are none. Separate from [listing] and [listedCards]. */
  val storedListedCards = MutableStateFlow<List<Card>?>(null)
  override fun observeListedCards(listing: CardListing): Flow<List<Card>?> = storedListedCards

  /** What it brings, a test adds to [storedListedCards] in here. */
  var onFetchNextPage: suspend (NextPage) -> Result<Unit> = { Result.success(Unit) }
  val nextPages = mutableListOf<NextPage>()
  override suspend fun fetchNextPage(listing: CardListing, after: CardKey?): Result<Unit> {
    val page = NextPage(listing, after)
    nextPages += page
    return onFetchNextPage(page)
  }

  var onRefreshExpansionPrices: suspend (ExpansionKey) -> Result<Unit> = { Result.success(Unit) }
  val expansionPriceRefreshes = mutableListOf<ExpansionKey>()
  override suspend fun refreshExpansionPrices(expansion: ExpansionKey): Result<Unit> {
    expansionPriceRefreshes += expansion
    return onRefreshExpansionPrices(expansion)
  }

  data class NextPage(val listing: CardListing, val after: CardKey?)

  data class Refresh(val keys: List<CardKey>, val withPrices: Boolean)
}
