package app.deckbox.expansions.catalog

import app.deckbox.common.test.db.testCatalog
import app.deckbox.common.test.time.FakeFatherTime
import app.deckbox.core.catalog.CatalogMode
import app.deckbox.core.di.AppScope
import app.deckbox.core.time.FatherTime
import app.deckbox.db.catalog.CatalogDao
import app.deckbox.db.catalog.SqlDelightCatalogDao
import app.deckbox.network.catalog.CatalogApi
import app.deckbox.network.test.FakeCatalogApi
import assertk.assertThat
import assertk.assertions.isInstanceOf
import dev.zacsweers.metro.DependencyGraph
import dev.zacsweers.metro.ForScope
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.createGraphFactory
import kotlin.test.Test
import kotlinx.coroutines.CoroutineScope

/** Nothing in the app asks for the repository yet, so this checks that the repository is bound and can be made. */
class CatalogExpansionGraphTest {

  @Test
  fun theRepositoryIsBoundInTheAppScope() = testCatalog { dao ->
    val graph = createGraphFactory<CatalogExpansionTestGraph.Factory>()
      .create(FakeCatalogApi(), dao, CatalogMode.Backend, FakeFatherTime(), backgroundScope)

    assertThat(graph.repository).isInstanceOf<StoreCatalogExpansionRepository>()
  }
}

@DependencyGraph(AppScope::class, excludes = [SqlDelightCatalogDao::class])
interface CatalogExpansionTestGraph {
  val repository: CatalogExpansionRepository

  @DependencyGraph.Factory
  fun interface Factory {
    fun create(
      @Provides api: CatalogApi,
      @Provides dao: CatalogDao,
      @Provides mode: CatalogMode,
      @Provides fatherTime: FatherTime,
      @Provides @ForScope(AppScope::class) scope: CoroutineScope,
    ): CatalogExpansionTestGraph
  }
}
