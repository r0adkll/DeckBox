package app.deckbox.db.user

import app.deckbox.common.test.coroutines.asTestDispatcherProvider
import app.deckbox.core.coroutines.DispatcherProvider
import app.deckbox.core.di.UserScope
import app.deckbox.core.session.UserSession
import assertk.assertFailure
import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isSameInstanceAs
import assertk.assertions.isTrue
import dev.zacsweers.metro.DependencyGraph
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.createGraphFactory
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlinx.coroutines.test.runTest

/** The bindings this module contributes to `UserScope`. No app graph has them yet. */
class UserDatabaseGraphTest {

  @Test
  fun aSessionHasOneDatabaseInAFileNamedByItsId() = runTest {
    val directory = Files.createTempDirectory("deckbox-user-graph").toFile()
    val graph = createGraphFactory<TestGraph.Factory>().create(
      userSession = UserSession.Anonymous("0a1b-2C"),
      directory = DesktopUserDatabaseDirectory(directory),
      dispatcherProvider = asTestDispatcherProvider(),
    )
    try {
      graph.writer.write { deckQueries.upsert(testDeck()) }

      assertThat(graph.database).isSameInstanceAs(graph.database)
      assertThat(graph.writer).isSameInstanceAs(graph.writer)
      assertThat(graph.database.deckQueries.selectAll().executeAsOne()).isEqualTo(testDeck())
      assertThat(graph.maintenance.run()).isTrue()
      assertThat(File(directory, "user-0a1b-2C.db").isFile).isTrue()
    } finally {
      graph.driver.driver.close()
      directory.deleteRecursively()
    }
  }

  @Test
  fun aSessionIdThatIsNotSafeInAFileNameIsRefused() {
    assertFailure { UserSession.Anonymous("").databaseFileName }
    assertFailure { UserSession.Anonymous("../other").databaseFileName }
  }

  @DependencyGraph(UserScope::class)
  interface TestGraph {
    val database: UserDatabase
    val driver: UserDatabaseDriver
    val writer: UserDatabaseWriter
    val maintenance: UserDatabaseMaintenance

    @DependencyGraph.Factory
    interface Factory {
      fun create(
        @Provides userSession: UserSession,
        @Provides directory: DesktopUserDatabaseDirectory,
        @Provides dispatcherProvider: DispatcherProvider,
      ): TestGraph
    }
  }
}
