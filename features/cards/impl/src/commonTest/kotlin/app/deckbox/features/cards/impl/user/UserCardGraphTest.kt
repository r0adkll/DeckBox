package app.deckbox.features.cards.impl.user

import app.deckbox.common.test.db.testDatabases
import app.deckbox.common.test.time.FakeFatherTime
import app.deckbox.core.catalog.CatalogMode
import app.deckbox.core.coroutines.DispatcherProvider
import app.deckbox.core.di.UserScope
import app.deckbox.core.time.FatherTime
import app.deckbox.db.user.QueueingUserDatabaseWriter
import app.deckbox.db.user.UserDatabaseReader
import app.deckbox.db.user.UserDatabaseWriter
import app.deckbox.features.cards.api.catalog.CatalogCardRepository
import app.deckbox.features.cards.api.user.FavoriteRepository
import app.deckbox.features.cards.api.user.UserCardRepository
import app.deckbox.features.cards.impl.catalog.StoreCatalogCardRepository
import app.deckbox.network.test.FakeCatalogApi
import assertk.assertThat
import assertk.assertions.isInstanceOf
import dev.zacsweers.metro.DependencyGraph
import dev.zacsweers.metro.ForScope
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.createGraphFactory
import kotlin.test.Test
import kotlinx.coroutines.CoroutineScope

/** Nothing in the app asks for the repositories yet, so this checks that they are bound and can be made. */
class UserCardGraphTest {

  @Test
  fun theRepositoriesAreBoundInTheUserScope() = testDatabases { databases ->
    val mode = CatalogMode.Backend
    val time = FakeFatherTime()
    val catalog = StoreCatalogCardRepository(FakeCatalogApi(), databases.catalog, mode, time, backgroundScope)
    val graph = createGraphFactory<UserCardTestGraph.Factory>().create(
      databases.userReader,
      databases.userWriter,
      catalog,
      mode,
      time,
      databases.dispatchers,
      backgroundScope,
    )

    assertThat(graph.favorites).isInstanceOf<DatabaseFavoriteRepository>()
    assertThat(graph.cards).isInstanceOf<DatabaseUserCardRepository>()
  }
}

@DependencyGraph(UserScope::class, excludes = [QueueingUserDatabaseWriter::class])
interface UserCardTestGraph {
  val favorites: FavoriteRepository
  val cards: UserCardRepository

  @DependencyGraph.Factory
  fun interface Factory {
    fun create(
      @Provides reader: UserDatabaseReader,
      @Provides writer: UserDatabaseWriter,
      @Provides catalog: CatalogCardRepository,
      @Provides mode: CatalogMode,
      @Provides fatherTime: FatherTime,
      @Provides dispatcherProvider: DispatcherProvider,
      @Provides @ForScope(UserScope::class) scope: CoroutineScope,
    ): UserCardTestGraph
  }
}
