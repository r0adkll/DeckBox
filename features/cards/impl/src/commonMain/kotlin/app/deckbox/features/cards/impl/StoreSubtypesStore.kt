package app.deckbox.features.cards.impl

import app.cash.sqldelight.coroutines.asFlow
import app.cash.sqldelight.coroutines.mapToList
import app.deckbox.DeckBoxDatabase
import app.deckbox.core.coroutines.DispatcherProvider
import app.deckbox.core.di.AppScope
import app.deckbox.features.cards.api.SubtypeStore
import app.deckbox.network.PokemonTcgApi
import app.deckbox.sqldelight.Subtypes
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.mapLatest
import org.mobilenativefoundation.store.store5.Fetcher
import org.mobilenativefoundation.store.store5.SourceOfTruth
import org.mobilenativefoundation.store.store5.StoreBuilder
import org.mobilenativefoundation.store.store5.impl.extensions.get

@ContributesBinding(AppScope::class)
@Inject
class StoreSubtypesStore(
  private val pokemonTcgApi: PokemonTcgApi,
  private val db: DeckBoxDatabase,
  private val dispatcherProvider: DispatcherProvider,
) : SubtypeStore {

  @OptIn(ExperimentalCoroutinesApi::class)
  private val subtypeStore = StoreBuilder
    .from(
      fetcher = Fetcher.ofResult { pokemonTcgApi.getSubtypes().asFetcherResult() },
      sourceOfTruth = SourceOfTruth.of(
        reader = {
          db.subtypeQueries.getAll()
            .asFlow()
            .mapToList(dispatcherProvider.databaseRead)
            .mapLatest {
              it.ifEmpty { null }
            }
        },
        writer = { _, rarities ->
          db.subtypeQueries.transaction {
            rarities.map { Subtypes(it) }.forEach {
              db.subtypeQueries.insert(it)
            }
          }
        },
        deleteAll = { db.subtypeQueries.deleteAll() },
      ),
    )
    .build()

  override suspend fun get(): List<String> {
    return subtypeStore.get(Unit)
  }
}
