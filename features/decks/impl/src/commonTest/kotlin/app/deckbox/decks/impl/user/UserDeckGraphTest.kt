package app.deckbox.decks.impl.user

import app.deckbox.common.test.db.testDatabases
import app.deckbox.common.test.time.FakeFatherTime
import app.deckbox.core.catalog.CatalogMode
import app.deckbox.core.di.UserScope
import app.deckbox.core.games.Game
import app.deckbox.core.time.FatherTime
import app.deckbox.db.user.QueueingUserDatabaseWriter
import app.deckbox.db.user.UserDatabaseReader
import app.deckbox.db.user.UserDatabaseWriter
import app.deckbox.features.cards.api.catalog.CatalogCardRepository
import app.deckbox.features.cards.impl.catalog.StoreCatalogCardRepository
import app.deckbox.features.decks.api.user.UserDeckRepository
import app.deckbox.games.api.GameDefinition
import app.deckbox.games.pokemon.impl.PokemonGameDefinition
import app.deckbox.network.test.FakeCatalogApi
import assertk.assertThat
import assertk.assertions.isInstanceOf
import dev.zacsweers.metro.DependencyGraph
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.createGraphFactory
import kotlin.test.Test

/** Nothing in the app asks for the repository yet, so this checks that it is bound and can be made. */
class UserDeckGraphTest {

  @Test
  fun theRepositoryIsBoundInTheUserScope() = testDatabases { databases ->
    val time = FakeFatherTime()
    val graph = createGraphFactory<UserDeckTestGraph.Factory>().create(
      databases.userReader,
      databases.userWriter,
      StoreCatalogCardRepository(FakeCatalogApi(), databases.catalog, CatalogMode.Backend, time, backgroundScope),
      mapOf(Game.Pokemon to PokemonGameDefinition),
      time,
    )

    assertThat(graph.repository).isInstanceOf<DatabaseUserDeckRepository>()
  }
}

@DependencyGraph(UserScope::class, excludes = [QueueingUserDatabaseWriter::class])
interface UserDeckTestGraph {
  val repository: UserDeckRepository

  @DependencyGraph.Factory
  fun interface Factory {
    fun create(
      @Provides reader: UserDatabaseReader,
      @Provides writer: UserDatabaseWriter,
      @Provides catalog: CatalogCardRepository,
      @Provides definitions: Map<Game, GameDefinition>,
      @Provides fatherTime: FatherTime,
    ): UserDeckTestGraph
  }
}
