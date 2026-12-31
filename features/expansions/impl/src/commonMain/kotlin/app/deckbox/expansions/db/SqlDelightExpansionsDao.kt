package app.deckbox.expansions.db

import app.cash.sqldelight.async.coroutines.awaitAsList
import app.cash.sqldelight.coroutines.asFlow
import app.cash.sqldelight.coroutines.mapToList
import app.cash.sqldelight.coroutines.mapToOne
import app.deckbox.DeckBoxDatabase
import app.deckbox.core.coroutines.DispatcherProvider
import app.deckbox.core.di.AppScope
import app.deckbox.core.model.Expansion
import app.deckbox.db.mapping.toEntity
import app.deckbox.db.mapping.toModel
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

@Inject
@ContributesBinding(AppScope::class)
class SqlDelightExpansionsDao(
  private val database: DeckBoxDatabase,
  private val dispatcherProvider: DispatcherProvider,
) : ExpansionsDao {

  override suspend fun getExpansions(): List<Expansion> = withContext(dispatcherProvider.databaseRead) {
    database.expansionQueries
      .getAll()
      .awaitAsList()
      .map { it.toModel() }
  }

  override fun observeExpansions(): Flow<List<Expansion>> {
    return database.expansionQueries
      .getAll()
      .asFlow()
      .mapToList(dispatcherProvider.databaseRead)
      .map { entity -> entity.map { it.toModel() } }
  }

  override fun observeExpansions(ptcgCodes: Set<String>): Flow<List<Expansion>> {
    return database.expansionQueries
      .getByPtcgCodes(ptcgCodes)
      .asFlow()
      .mapToList(dispatcherProvider.databaseRead)
      .map { entity -> entity.map { it.toModel() } }
  }

  override fun observeExpansion(id: String): Flow<Expansion> {
    return database.expansionQueries
      .getById(id)
      .asFlow()
      .mapToOne(dispatcherProvider.databaseRead)
      .map { it.toModel() }
  }

  override suspend fun insertExpansions(expansions: List<Expansion>) = withContext(dispatcherProvider.databaseWrite) {
    database.transaction {
      expansions.forEach { expansion ->
        database.expansionQueries.insert(expansion.toEntity())
        // The row may already exist from a card, whose embedded expansion can lack legalities
        expansion.legalities?.let {
          database.expansionQueries.fillMissingLegalities(
            legalitiesUnlimited = it.unlimited,
            legalitiesStandard = it.standard,
            legalitiesExpanded = it.expanded,
            id = expansion.id,
          )
        }
      }
    }
  }

  override suspend fun deleteExpansion(id: String): Unit = withContext(dispatcherProvider.databaseWrite) {
    database.expansionQueries.deleteById(id)
  }

  override suspend fun deleteExpansions(): Unit = withContext(dispatcherProvider.databaseWrite) {
    database.expansionQueries.deleteAll()
  }
}
