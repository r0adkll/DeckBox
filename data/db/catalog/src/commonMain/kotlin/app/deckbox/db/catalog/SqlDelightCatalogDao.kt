package app.deckbox.db.catalog

import app.cash.sqldelight.Query
import app.cash.sqldelight.coroutines.asFlow
import app.deckbox.core.cards.CardKey
import app.deckbox.core.cards.ExpansionKey
import app.deckbox.core.coroutines.DispatcherProvider
import app.deckbox.core.di.AppScope
import app.deckbox.core.games.Game
import app.deckbox.core.pricing.headlinePrice
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlin.time.Instant
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.withContext

@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
@Inject
class SqlDelightCatalogDao(
  private val database: CatalogDatabase,
  private val dispatchers: DispatcherProvider,
) : CatalogDao {

  // Unlimited, so that a save never waits for a collector. With no collector nothing is kept.
  private val saved = MutableSharedFlow<List<CardKey>>(extraBufferCapacity = Int.MAX_VALUE)
  override val savedCards: Flow<List<CardKey>> = saved

  override fun observeExpansions(game: Game, language: String): Flow<ExpansionList> {
    val expansions = database.expansionsQueries.selectByGame(game, language)
    val sync = database.expansionsQueries.selectSync(game, language)
    return observe(expansions, sync) {
      ExpansionList(expansions.decodeAsList(), sync.decodeAsList().singleOrNull()?.fetched_at)
    }
  }

  override fun observeExpansion(key: ExpansionKey): Flow<Expansions?> {
    val query = database.expansionsQueries.selectByKeys(listOf(key))
    return observe(query) { query.decodeAsList().singleOrNull() }
  }

  override suspend fun expansion(key: ExpansionKey): Expansions? = read {
    database.expansionsQueries.selectByKeys(listOf(key)).decodeAsList().singleOrNull()
  }

  override suspend fun saveExpansions(
    game: Game,
    language: String,
    expansions: List<Expansions>,
    fetchedAt: Instant,
  ) = write {
    expansions.forEach { database.expansionsQueries.upsert(it.copy(is_complete = true)) }
    database.expansionsQueries.upsertSync(Expansion_sync(game, language, fetchedAt))
  }

  override suspend fun saveExpansion(expansion: Expansions) = write {
    database.expansionsQueries.upsert(expansion.copy(is_complete = true))
  }

  override fun observeCards(keys: List<CardKey>): Flow<List<CatalogCard>> =
    observeCards(database.cardsQueries.selectByKeys(keys)) { cards ->
      val byKey = cards.associateBy { it.key }
      keys.distinct().mapNotNull(byKey::get)
    }

  override suspend fun saveCards(cards: List<CatalogCard>) = write(cards) { cards.forEach(::saveCard) }

  override suspend fun savePrices(prices: List<VariantPrices>) = write {
    prices.forEach(::saveVariantPrices)
    prices.map { it.card }.distinct().forEach(::updateHeadlinePrice)
  }

  override fun observeResultPages(request: ResultRequest): Flow<List<Result_pages>> {
    val query = database.resultPagesQueries.selectByRequest(request.game, request.language, request.request)
    return observe(query) { query.decodeAsList() }
  }

  override fun observeResultCards(request: ResultRequest): Flow<List<CatalogCard>> =
    observeCards(database.resultPagesQueries.selectCards(request.game, request.language, request.request))

  override suspend fun resultPage(request: ResultRequest, page: Int): ResultPage? = read {
    val queries = database.resultPagesQueries
    queries.selectPage(request.game, request.language, request.request, page).decodeAsList().singleOrNull()?.let {
      val cards = queries.selectPageCards(request.game, request.language, request.request, page).decodeAsList()
      ResultPage(it, hydrate(cards))
    }
  }

  // The query listens to the pages, their rows and the cards. Saving a card or its prices always writes the card's row.
  // No conflate() here: `asFlow` conflates by itself, and another would start listening only when it is dispatched.
  override fun resultChanges(request: ResultRequest): Flow<Unit> =
    database.resultPagesQueries.selectCards(request.game, request.language, request.request)
      .asFlow()
      .drop(1)
      .map { }

  override suspend fun saveResultPage(
    request: ResultRequest,
    page: Int,
    count: Int,
    totalCount: Int,
    nextPage: Int?,
    fetchedAt: Instant,
    cards: List<CatalogCard>,
    removeOthers: Boolean,
  ) = write(cards) {
    val queries = database.resultPagesQueries
    if (removeOthers) queries.deleteByRequest(request.game, request.language, request.request)
    cards.forEach(::saveCard)
    queries.upsert(
      game = request.game,
      language = request.language,
      request = request.request,
      page = page,
      count = count,
      total_count = totalCount,
      next_page = nextPage,
      fetched_at = fetchedAt,
    )
    val pageId = queries.selectPage(request.game, request.language, request.request, page).executeAsOne().id
    queries.deleteCards(pageId)
    cards.forEachIndexed { position, card ->
      queries.upsertCard(Result_page_cards(pageId, card.card.key, position))
    }
  }

  override suspend fun deleteResultPages(request: ResultRequest) = write {
    database.resultPagesQueries.deleteByRequest(request.game, request.language, request.request)
  }

  private fun saveCard(card: CatalogCard) {
    val key = card.card.key
    database.expansionsQueries.insertIfAbsent(card.expansion.copy(is_complete = false))
    database.cardsQueries.upsert(card.card)

    database.cardVariantsQueries.deleteOthers(key, card.variants.map { it.name })
    card.variants.forEach { saveVariant(it) }
    if (card.variants.any { it.raw_prices != null }) updateHeadlinePrice(key)
  }

  private fun saveVariant(variant: Card_variants) {
    require((variant.raw_prices == null) == (variant.prices_fetched_at == null)) {
      "Raw prices and their fetch time are written together: ${variant.card_key.value}, ${variant.name}"
    }
    database.cardVariantsQueries
      .upsert(variant.card_key, variant.name, variant.position, variant.images, variant.attributes)
    if (variant.raw_prices != null && variant.prices_fetched_at != null) {
      saveVariantPrices(
        VariantPrices(
          card = variant.card_key,
          variant = variant.name,
          rawPrices = variant.raw_prices,
          gradedPrices = variant.graded_prices,
          fetchedAt = variant.prices_fetched_at,
          refreshNotBefore = variant.prices_refresh_not_before,
        ),
      )
    }
  }

  /** The only writer of price columns. The queries keep stored prices that are newer. */
  private fun saveVariantPrices(prices: VariantPrices) {
    val queries = database.cardVariantsQueries
    queries.updateRawPrices(
      raw_prices = prices.rawPrices,
      prices_fetched_at = prices.fetchedAt,
      prices_refresh_not_before = prices.refreshNotBefore,
      card_key = prices.card,
      name = prices.variant,
    )
    if (prices.gradedPrices != null) {
      queries.updateGradedPrices(
        graded_prices = prices.gradedPrices,
        card_key = prices.card,
        name = prices.variant,
        prices_fetched_at = prices.fetchedAt,
      )
    }
  }

  /** From the stored variants, because a response may lack some of them or have older prices than they do. */
  private fun updateHeadlinePrice(card: CardKey) {
    val variants = database.cardVariantsQueries.selectByCards(listOf(card)).decodeAsList()
    val headline = headlinePrice(card.language, variants.map { it.raw_prices.orEmpty() })
    database.cardsQueries.updateHeadlinePrice(headline?.market, headline?.currency, card)
  }

  private fun observeCards(
    query: Query<Cards>,
    arrange: (List<Cards>) -> List<Cards> = { it },
  ): Flow<List<CatalogCard>> {
    // Only for their listeners: a change to any variant or expansion runs the read again
    val variants = database.cardVariantsQueries.selectByCards(emptyList())
    val expansions = database.expansionsQueries.selectByKeys(emptyList())
    return observe(query, variants, expansions) { hydrate(arrange(query.decodeAsList())) }
  }

  private fun hydrate(cards: List<Cards>): List<CatalogCard> {
    val undecodable = mutableSetOf<String?>()
    val variants = database.cardVariantsQueries.selectByCards(cards.map { it.key }.distinct())
      .decodeAsList(onUndecodable = { undecodable += it })
      .groupBy { it.card_key }
    val expansions = database.expansionsQueries.selectByKeys(cards.map { it.expansion_key }.distinct())
      .decodeAsList()
      .associateBy { it.key }

    return cards.mapNotNull { card ->
      val expansion = expansions[card.expansion_key]
      if (expansion == null || card.key.value in undecodable) {
        null
      } else {
        CatalogCard(card, expansion, variants[card.key].orEmpty())
      }
    }
  }

  private fun <T> observe(vararg queries: Query<Any>, block: () -> T): Flow<T> =
    merge(*queries.map { it.asFlow() }.toTypedArray())
      .conflate()
      .map { read(block) }
      .distinctUntilChanged()

  /** One transaction, so that several queries see the same state. */
  private suspend fun <T> read(block: () -> T): T = withContext(dispatchers.databaseRead) {
    database.transactionWithResult { block() }
  }

  /** @param cards the cards that [block] saves, for [savedCards] */
  private suspend fun write(
    cards: List<CatalogCard> = emptyList(),
    block: () -> Unit,
  ) = withContext(dispatchers.databaseWrite) {
    database.transaction { block() }
    // In here, so that a caller cancelled after the commit does not lose it
    if (cards.isNotEmpty()) saved.tryEmit(cards.map { it.card.key })
    Unit
  }
}
