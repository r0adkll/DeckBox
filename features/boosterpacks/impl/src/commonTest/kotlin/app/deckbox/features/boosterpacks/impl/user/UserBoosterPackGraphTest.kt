package app.deckbox.features.boosterpacks.impl.user

import app.deckbox.common.test.db.testDatabases
import app.deckbox.common.test.time.FakeFatherTime
import app.deckbox.core.di.UserScope
import app.deckbox.core.time.FatherTime
import app.deckbox.db.user.QueueingUserDatabaseWriter
import app.deckbox.db.user.UserDatabaseReader
import app.deckbox.db.user.UserDatabaseWriter
import app.deckbox.features.boosterpacks.api.user.UserBoosterPackRepository
import app.deckbox.features.cards.api.catalog.CatalogCardRepository
import app.deckbox.features.cards.test.catalog.FakeCatalogCardRepository
import assertk.assertThat
import assertk.assertions.isInstanceOf
import dev.zacsweers.metro.DependencyGraph
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.createGraphFactory
import kotlin.test.Test

/** Nothing in the app asks for the repository yet, so this checks that it is bound and can be made. */
class UserBoosterPackGraphTest {

  @Test
  fun theRepositoryIsBoundInTheUserScope() = testDatabases { databases ->
    val graph = createGraphFactory<UserBoosterPackTestGraph.Factory>()
      .create(databases.userReader, databases.userWriter, FakeCatalogCardRepository(), FakeFatherTime())

    assertThat(graph.repository).isInstanceOf<DatabaseUserBoosterPackRepository>()
  }
}

@DependencyGraph(UserScope::class, excludes = [QueueingUserDatabaseWriter::class])
interface UserBoosterPackTestGraph {
  val repository: UserBoosterPackRepository

  @DependencyGraph.Factory
  fun interface Factory {
    fun create(
      @Provides reader: UserDatabaseReader,
      @Provides writer: UserDatabaseWriter,
      @Provides catalog: CatalogCardRepository,
      @Provides fatherTime: FatherTime,
    ): UserBoosterPackTestGraph
  }
}
