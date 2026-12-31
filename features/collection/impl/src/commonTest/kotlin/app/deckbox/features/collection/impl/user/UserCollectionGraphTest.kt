package app.deckbox.features.collection.impl.user

import app.deckbox.common.test.db.testDatabases
import app.deckbox.common.test.time.FakeFatherTime
import app.deckbox.core.di.UserScope
import app.deckbox.core.time.FatherTime
import app.deckbox.db.user.QueueingUserDatabaseWriter
import app.deckbox.db.user.UserDatabaseReader
import app.deckbox.db.user.UserDatabaseWriter
import app.deckbox.features.collection.api.user.UserCollectionRepository
import assertk.assertThat
import assertk.assertions.isInstanceOf
import dev.zacsweers.metro.DependencyGraph
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.createGraphFactory
import kotlin.test.Test

/** Nothing in the app asks for the repository yet, so this checks that it is bound and can be made. */
class UserCollectionGraphTest {

  @Test
  fun theRepositoryIsBoundInTheUserScope() = testDatabases { databases ->
    val graph = createGraphFactory<UserCollectionTestGraph.Factory>()
      .create(databases.userReader, databases.userWriter, FakeFatherTime())

    assertThat(graph.repository).isInstanceOf<DatabaseUserCollectionRepository>()
  }
}

@DependencyGraph(UserScope::class, excludes = [QueueingUserDatabaseWriter::class])
interface UserCollectionTestGraph {
  val repository: UserCollectionRepository

  @DependencyGraph.Factory
  fun interface Factory {
    fun create(
      @Provides reader: UserDatabaseReader,
      @Provides writer: UserDatabaseWriter,
      @Provides fatherTime: FatherTime,
    ): UserCollectionTestGraph
  }
}
