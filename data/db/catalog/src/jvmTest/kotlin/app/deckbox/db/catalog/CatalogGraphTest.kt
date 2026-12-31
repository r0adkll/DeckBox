package app.deckbox.db.catalog

import app.deckbox.core.coroutines.DispatcherProvider
import app.deckbox.core.di.AppScope
import app.deckbox.core.games.Game
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isSameInstanceAs
import dev.zacsweers.metro.DependencyGraph
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.createGraphFactory
import java.nio.file.Files
import kotlin.test.Test
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

/** The app does not use the module yet, so this checks that its bindings make a graph. */
class CatalogGraphTest {

  @Test
  fun theDaoAndTheCleanerShareOneDatabase() = runBlocking {
    val directory = Files.createTempDirectory("catalog-graph-test").toFile()
    try {
      val graph = createGraphFactory<CatalogTestGraph.Factory>().create(
        DesktopCatalogDirectory(directory),
        DispatcherProvider(
          io = Dispatchers.IO,
          databaseWrite = Dispatchers.IO,
          databaseRead = Dispatchers.IO,
          computation = Dispatchers.Default,
          main = Dispatchers.Default,
        ),
      )
      assertThat(graph.database).isSameInstanceAs(graph.database)

      graph.dao.saveExpansions(Game.Pokemon, "en", listOf(expansionRow), expansionRow.fetched_at)
      assertThat(graph.dao.observeExpansions(Game.Pokemon, "en").first().expansions).containsExactly(expansionRow)

      graph.cleaner.clear()
      assertThat(graph.dao.observeExpansions(Game.Pokemon, "en").first().expansions).isEmpty()
    } finally {
      directory.deleteRecursively()
    }
    Unit
  }
}

@DependencyGraph(AppScope::class)
interface CatalogTestGraph {
  val database: CatalogDatabase
  val dao: CatalogDao
  val cleaner: CatalogDatabaseCleaner

  @DependencyGraph.Factory
  fun interface Factory {
    fun create(
      @Provides directory: DesktopCatalogDirectory,
      @Provides dispatchers: DispatcherProvider,
    ): CatalogTestGraph
  }
}
