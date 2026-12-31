package app.deckbox.db.catalog

import app.cash.sqldelight.Query
import app.cash.sqldelight.coroutines.asFlow
import app.deckbox.core.cards.CardKey
import app.deckbox.core.cards.ExpansionKey
import app.deckbox.core.coroutines.DispatcherProvider
import app.deckbox.core.di.AppScope
import app.deckbox.core.games.Game
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import kotlin.time.Instant
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.withContext

@Inject
@ContributesBinding(AppScope::class)
class SqlDelightCatalogDao(
  private val database: CatalogDatabase,
  private val dispatchers: DispatcherProvider,
) : CatalogDao {

  override fun observeExpansions(game: Game, language: String): Flow<List<Expansions>> {
    val query = database.expansionsQueries.selectByGame(game, language)
    return observe(query) { query.decodeAsList() }
  }

  override suspend fun expansion(key: ExpansionKey): Expansions? = read {
    database.expansionsQueries.selectByKeys(listOf(key)).decodeAsList().singleOrNull()
  }

  override suspend fun expansionsFetchedAt(game: Game, language: String): Instant? = read {
    database.expansionsQueries.selectSync(game, language).decodeAsList().singleOrNull()?.fetched_at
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

  override fun observeCards(keys: List<CardKey>): Flow<List<CatalogCard>> =
    observeCards(database.cardsQueries.selectByKeys(keys)) { cards ->
      val byKey = cards.associateBy { it.key }
      keys.distinct().mapNotNull(byKey::get)
    }

  override suspend fun saveCards(cards: List<CatalogCard>) = write { cards.forEach(::saveCard) }

  override fun observeResultPages(request: ResultRequest): Flow<List<Result_pages>> {
    val query = database.resultPagesQueries.selectByRequest(request.game, request.language, request.request)
    return observe(query) { query.decodeAsList() }
  }

  override fun observeResultCards(request: ResultRequest): Flow<List<CatalogCard>> =
    observeCards(database.resultPagesQueries.selectCards(request.game, request.language, request.request))

  override suspend fun saveResultPage(
    request: ResultRequest,
    page: Int,
    count: Int,
    totalCount: Int,
    nextPage: Int?,
    fetchedAt: Instant,
    cards: List<CatalogCard>,
  ) = write {
    val queries = database.resultPagesQueries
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
    if (card.variants.any { it.raw_prices != null }) {
      database.cardsQueries.updateHeadlinePrice(card.card.headline_price, card.card.headline_currency, key)
    }

    database.cardVariantsQueries.deleteOthers(key, card.variants.map { it.name })
    card.variants.forEach { saveVariant(it) }
  }

  private fun saveVariant(variant: Card_variants) {
    require((variant.raw_prices == null) == (variant.prices_fetched_at == null)) {
      "Raw prices and their fetch time are written together: ${variant.card_key.value}, ${variant.name}"
    }
    val queries = database.cardVariantsQueries
    queries.upsert(variant.card_key, variant.name, variant.position, variant.images, variant.attributes)
    if (variant.raw_prices != null) {
      queries.updateRawPrices(
        raw_prices = variant.raw_prices,
        prices_fetched_at = variant.prices_fetched_at,
        prices_refresh_not_before = variant.prices_refresh_not_before,
        card_key = variant.card_key,
        name = variant.name,
      )
    }
    if (variant.graded_prices != null) {
      queries.updateGradedPrices(variant.graded_prices, variant.card_key, variant.name)
    }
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

  private suspend fun write(block: () -> Unit) = withContext(dispatchers.databaseWrite) {
    database.transaction { block() }
  }
}
