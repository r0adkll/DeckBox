package app.deckbox.expansions.catalog

import app.deckbox.backend.contract.ExpansionDto
import app.deckbox.core.cards.Expansion
import app.deckbox.core.cards.ExpansionKey
import app.deckbox.core.catalog.CatalogFreshness
import app.deckbox.core.catalog.CatalogMode
import app.deckbox.core.catalog.Freshness
import app.deckbox.core.catalog.Stored
import app.deckbox.core.catalog.askedByUser
import app.deckbox.core.di.AppScope
import app.deckbox.core.games.Game
import app.deckbox.core.time.FatherTime
import app.deckbox.core.time.nowInstant
import app.deckbox.db.catalog.CatalogDao
import app.deckbox.db.mapping.store.CatalogStore
import app.deckbox.db.mapping.toExpansion
import app.deckbox.db.mapping.toExpansionRow
import app.deckbox.db.mapping.toExpansionRows
import app.deckbox.network.catalog.CatalogApi
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.ForScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
@Inject
class StoreCatalogExpansionRepository(
  api: CatalogApi,
  private val dao: CatalogDao,
  private val mode: CatalogMode,
  fatherTime: FatherTime,
  @ForScope(AppScope::class) private val scope: CoroutineScope,
) : CatalogExpansionRepository {

  /** @property isAsked whether the user asked for it. The store makes its requests where that is not known otherwise */
  private data class ListKey(val game: Game, val language: String, val isAsked: Boolean = false)

  private val lists = CatalogStore<ListKey, List<ExpansionDto>, Stored<List<Expansion>>>(
    scope = scope,
    fetch = { key ->
      if (key.isAsked) {
        askedByUser { api.getExpansions(key.game, key.language) }
      } else {
        api.getExpansions(key.game, key.language)
      }
    },
    read = { key -> observeStoredExpansions(key.game, key.language) },
    write = { key, response ->
      val now = fatherTime.nowInstant()
      dao.saveExpansions(key.game, key.language, response.toExpansionRows(now), now)
    },
    refetches = { mode.refetches(it.freshness, fatherTime.nowInstant()) },
  )

  private val expansions = CatalogStore<ExpansionKey, ExpansionDto, Stored<Expansion>>(
    scope = scope,
    fetch = { key -> api.getExpansion(key.game, key.language, key.id) },
    read = { key ->
      dao.observeExpansion(key).map { row ->
        row?.takeIf { it.is_complete }?.let {
          Stored(it.toExpansion(), Freshness(it.fetched_at, CatalogFreshness.ExpansionList))
        }
      }
    },
    write = { _, response -> dao.saveExpansion(response.toExpansionRow(fatherTime.nowInstant())) },
    refetches = { mode.refetches(it.freshness, fatherTime.nowInstant()) },
  )

  override fun observeExpansions(game: Game, language: String): Flow<Stored<List<Expansion>>> =
    lists.observe(ListKey(game, language))

  override fun observeStoredExpansions(game: Game, language: String): Flow<Stored<List<Expansion>>?> =
    dao.observeExpansions(game, language).map { list ->
      // Until the list itself was fetched, the rows are only those that cards brought along
      list.fetchedAt?.let { fetchedAt ->
        Stored(list.expansions.map { it.toExpansion() }, Freshness(fetchedAt, CatalogFreshness.ExpansionList))
      }
    }

  override fun observeExpansion(key: ExpansionKey): Flow<Stored<Expansion>> = expansions.observe(key)

  // In backend mode it goes on sharing the request of an observer
  override suspend fun refreshExpansions(game: Game, language: String): Result<Unit> =
    scope.async { lists.refresh(ListKey(game, language, isAsked = mode == CatalogMode.Direct)) }.await()
}
