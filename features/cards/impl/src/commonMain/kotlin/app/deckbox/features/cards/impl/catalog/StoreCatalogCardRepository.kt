package app.deckbox.features.cards.impl.catalog

import androidx.paging.ExperimentalPagingApi
import androidx.paging.InvalidatingPagingSourceFactory
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import app.deckbox.backend.contract.CardDto
import app.deckbox.core.cards.Card
import app.deckbox.core.cards.CardKey
import app.deckbox.core.cards.ExpansionKey
import app.deckbox.core.catalog.CatalogMode
import app.deckbox.core.catalog.askedByUserContext
import app.deckbox.core.di.AppScope
import app.deckbox.core.games.Game
import app.deckbox.core.logging.bark
import app.deckbox.core.pricing.PriceRefresh
import app.deckbox.core.time.FatherTime
import app.deckbox.core.time.nowInstant
import app.deckbox.db.catalog.CatalogDao
import app.deckbox.db.catalog.ResultRequest
import app.deckbox.db.mapping.store.CatalogStore
import app.deckbox.db.mapping.toCatalogCard
import app.deckbox.db.mapping.toCatalogCards
import app.deckbox.db.mapping.toVariantPrices
import app.deckbox.features.cards.api.catalog.CardListing
import app.deckbox.features.cards.api.catalog.CatalogCardRepository
import app.deckbox.features.cards.api.catalog.StoredCard
import app.deckbox.features.cards.api.catalog.StoredListing
import app.deckbox.network.catalog.CatalogApi
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.ForScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Instant
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.updateAndGet
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
@Inject
class StoreCatalogCardRepository(
  private val api: CatalogApi,
  private val dao: CatalogDao,
  private val mode: CatalogMode,
  private val fatherTime: FatherTime,
  @ForScope(AppScope::class) private val scope: CoroutineScope,
) : CatalogCardRepository {

  private val cards = CatalogStore<CardKey, CardDto, StoredCard>(
    scope = scope,
    fetch = { key -> api.getCard(key.game, key.language, key.id) },
    read = { key -> observeCards(listOf(key)).map { it.singleOrNull() } },
    write = { _, response -> dao.saveCards(listOf(response.toCatalogCard(fatherTime.nowInstant()))) },
    refetches = { stored ->
      val now = fatherTime.nowInstant()
      // Prices that were never fetched are not stored data, so both modes fetch them
      !stored.hasAllPrices ||
        mode.refetches(stored.details, now) ||
        stored.prices?.let { mode.refetches(it, now) } == true
    },
  )

  /**
   * The cards that the last response about them called missing, and when. Kept in memory: a new process asks once more.
   */
  private val unknown = MutableStateFlow(emptyMap<CardKey, Instant>())

  private val priceRefreshes = Mutex()

  /** One for each listing that was opened, so that its next page is fetched once. See [CardListingFetcher]. */
  private val nextPages = MutableStateFlow(emptyMap<ResultRequest, Mutex>())

  override val fetchedCards: Flow<List<CardKey>> = dao.savedCards

  override fun observeCard(key: CardKey): Flow<StoredCard> = cards.observe(key)

  override fun observeCards(keys: List<CardKey>): Flow<List<StoredCard>> =
    dao.observeCards(keys).map { cards -> cards.mapNotNull { it.toStoredCard(mode) } }

  override suspend fun refresh(keys: List<CardKey>, withPrices: Boolean): Result<Unit> =
    carryOut { fetch(keys, withPrices) }

  private suspend fun fetch(keys: List<CardKey>, withPrices: Boolean): Result<Unit> {
    for (batch in keys.toBatches()) {
      // A card that does not exist is never stored, and must not keep graded prices from the others
      val pricesOnly = withPrices && areStoredAndCurrent(batch - unknown.value.keys)
      val result = if (pricesOnly) fetchPrices(batch) else fetchCards(batch)
      if (result.isFailure) return result
    }
    return Result.success(Unit)
  }

  private fun List<CardKey>.toBatches(): List<List<CardKey>> = distinct()
    .groupBy { it.game to it.language }
    .flatMap { (_, group) -> group.chunked(BATCH_SIZE) }

  override fun observeMissing(keys: List<CardKey>): Flow<Set<CardKey>> =
    combine(observeCards(keys), unknown) { stored, unknown -> missing(keys, stored, unknown) }.distinctUntilChanged()

  override fun observePriceRefresh(keys: List<CardKey>): Flow<PriceRefresh> = observeKeysThatWantPrices(keys)
    .map { wanted ->
      when {
        wanted.isEmpty() -> PriceRefresh.None
        mode == CatalogMode.Backend -> PriceRefresh.Automatic
        // One credit for each batch call. Design 0002, "Direct mode"
        else -> PriceRefresh.OnRequest(credits = wanted.toBatches().size)
      }
    }
    .distinctUntilChanged()

  override suspend fun refreshPrices(keys: List<CardKey>): Result<Unit> = carryOut {
    priceRefreshes.withLock { fetch(observeKeysThatWantPrices(keys).first(), withPrices = true) }
  }

  /**
   * In backend mode a price is not stale before the backend can have a newer one. See [toStoredCard].
   *
   * A card that is [missing] is left out, or it would cost a request each time.
   */
  private fun observeKeysThatWantPrices(keys: List<CardKey>): Flow<List<CardKey>> =
    combine(observeCards(keys), unknown) { stored, unknown ->
      val now = fatherTime.nowInstant()
      val byKey = stored.associateBy { it.card.key }
      (keys - missing(keys, stored, unknown)).filter { key -> byKey[key]?.wantsPrices(now) != false }
    }

  /** Those of [keys] that are in [unknown], and that no later response has stored. */
  private fun missing(keys: List<CardKey>, stored: List<StoredCard>, unknown: Map<CardKey, Instant>): Set<CardKey> {
    val byKey = stored.associateBy { it.card.key }
    return keys.filterTo(mutableSetOf()) { key ->
      val missingSince = unknown[key]
      val card = byKey[key]
      missingSince != null && (card == null || card.details.fetchedAt <= missingSince)
    }
  }

  private suspend fun areStoredAndCurrent(keys: List<CardKey>): Boolean {
    val stored = observeCards(keys).first()
    val now = fatherTime.nowInstant()
    return stored.size == keys.size && stored.none { it.details.isStale(now) }
  }

  private suspend fun fetchCards(batch: List<CardKey>): Result<Unit> {
    val (game, language) = batch.gameAndLanguage()
    return api.getCards(game, language, batch.map { it.id }).store { response ->
      noteMissing(batch, response.missing)
      dao.saveCards(response.items.toCatalogCards(fatherTime.nowInstant()))
    }
  }

  private suspend fun fetchPrices(batch: List<CardKey>): Result<Unit> {
    val (game, language) = batch.gameAndLanguage()
    return api.getPrices(game, language, batch.map { it.id }).store { response ->
      noteMissing(batch, response.missing)
      dao.savePrices(response.toVariantPrices(game, language))
    }
  }

  override suspend fun refreshExpansionPrices(expansion: ExpansionKey): Result<Unit> =
    api.getExpansionPrices(expansion.game, expansion.language, expansion.id).store { response ->
      val prices = response.toVariantPrices(expansion.game, expansion.language)
      unknown.update { it - prices.map { price -> price.card }.toSet() }
      dao.savePrices(prices)
    }

  @OptIn(ExperimentalPagingApi::class)
  override fun pageCards(listing: CardListing): Flow<PagingData<Card>> = channelFlow {
    val request = listing.toResultRequest()
    val sources = InvalidatingPagingSourceFactory { CardListingPagingSource(dao, request) }
    // `resultChanges` listens as soon as it is collected, and undispatched that is before the pager reads anything
    launch(start = CoroutineStart.UNDISPATCHED) {
      dao.resultChanges(request).collect { sources.invalidate() }
    }
    val pager = Pager(
      config = PagingConfig,
      remoteMediator = CardListingRemoteMediator(listing, fetcher(listing), dao, mode, fatherTime),
      pagingSourceFactory = sources,
    )
    pager.flow.collect(::send)
  }

  override fun observeListing(listing: CardListing): Flow<StoredListing?> =
    dao.observeResultPages(listing.toResultRequest())
      .map { it.toStoredListing(listing.window(mode)) }
      .distinctUntilChanged()

  override fun observeListedCards(listing: CardListing): Flow<List<Card>?> {
    val request = listing.toResultRequest()
    return dao.observeResultPages(request)
      .map { pages -> pages.withoutGaps().ifEmpty { null }?.let { dao.listedCards(request, it) } }
      .distinctUntilChanged()
  }

  override suspend fun fetchNextPage(listing: CardListing, after: CardKey?): Result<Unit> = carryOut {
    fetcher(listing).fetchNext(after)
  }

  /** Finishes [request] even if the caller is cancelled, so that asking again does not spend a request twice. */
  private suspend fun carryOut(request: suspend () -> Result<Unit>): Result<Unit> = scope.async(askedByUserContext()) {
    try {
      request()
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Result.failure(e)
    }
  }.await()

  private fun fetcher(listing: CardListing): CardListingFetcher {
    val request = listing.toResultRequest()
    val mutex = nextPages.updateAndGet { if (request in it) it else it + (request to Mutex()) }.getValue(request)
    return CardListingFetcher(listing, api, dao, fatherTime, mutex)
  }

  /** Stores a response with [save]. A database that cannot take it is a failure too, not a crash. */
  private suspend fun <T> Result<T>.store(save: suspend (T) -> Unit): Result<Unit> = fold(
    onSuccess = {
      try {
        Result.success(save(it))
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        Result.failure(e)
      }
    },
    onFailure = { Result.failure(it) },
  )

  private fun List<CardKey>.gameAndLanguage(): Pair<Game, String> = first().let { it.game to it.language }

  private fun noteMissing(batch: List<CardKey>, ids: List<String>) {
    val missing = batch.filter { it.id in ids }.toSet()
    val now = fatherTime.nowInstant()
    unknown.update { it - batch.toSet() + missing.associateWith { now } }
    if (missing.isNotEmpty()) bark { "Unknown cards: $missing" }
  }

  private companion object {
    /** The most ids that a batch call takes, and the size of a page. Design 0002, "App-facing API". */
    const val BATCH_SIZE = 100
    const val PAGE_SIZE = 100

    /**
     * The prefetch distance is well under a page. With Paging's default of a whole page, opening a listing would
     * fetch its second page at once, which in direct mode is a credit for cards the user may never scroll to.
     */
    val PagingConfig = PagingConfig(
      pageSize = PAGE_SIZE,
      prefetchDistance = 20,
      initialLoadSize = PAGE_SIZE,
      enablePlaceholders = false,
    )
  }
}
