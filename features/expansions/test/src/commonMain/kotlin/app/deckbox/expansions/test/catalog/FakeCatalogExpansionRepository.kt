package app.deckbox.expansions.test.catalog

import app.deckbox.core.cards.Expansion
import app.deckbox.core.cards.ExpansionKey
import app.deckbox.core.catalog.Stored
import app.deckbox.core.games.Game
import app.deckbox.expansions.catalog.CatalogExpansionRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map

/**
 * Serves [expansions] and [expansion] for whatever is asked, and records what that was. Each is null until a test sets
 * it, so its flow emits nothing; a failure is thrown to the collector.
 */
class FakeCatalogExpansionRepository : CatalogExpansionRepository {

  val expansions = MutableStateFlow<Result<Stored<List<Expansion>>>?>(null)
  val observedLists = mutableListOf<Pair<Game, String>>()
  override fun observeExpansions(game: Game, language: String): Flow<Stored<List<Expansion>>> {
    observedLists += game to language
    return expansions.filterNotNull().map { it.getOrThrow() }
  }

  /** What is set in [expansions], or null. A failure counts as nothing stored. */
  override fun observeStoredExpansions(game: Game, language: String): Flow<Stored<List<Expansion>>?> =
    expansions.map { it?.getOrNull() }

  val expansion = MutableStateFlow<Result<Stored<Expansion>>?>(null)
  val observedKeys = mutableListOf<ExpansionKey>()
  override fun observeExpansion(key: ExpansionKey): Flow<Stored<Expansion>> {
    observedKeys += key
    return expansion.filterNotNull().map { it.getOrThrow() }
  }

  /** Answers a refresh. It can suspend to keep it running. */
  var onRefresh: suspend (Game, String) -> Result<Unit> = { _, _ -> Result.success(Unit) }
  val refreshes = mutableListOf<Pair<Game, String>>()
  override suspend fun refreshExpansions(game: Game, language: String): Result<Unit> {
    refreshes += game to language
    return onRefresh(game, language)
  }
}
