package app.deckbox.expansions.test

import app.deckbox.core.model.Expansion
import app.deckbox.expansions.ExpansionsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/**
 * Serves [expansions] and [expansion]. Each is null until a test sets it, so flows emit nothing and
 * suspend functions suspend; a failure is thrown to the caller or collector.
 */
class FakeExpansionsRepository : ExpansionsRepository {

  val expansion = MutableStateFlow<Result<Expansion>?>(null)
  val requestedIds = mutableListOf<String>()
  override suspend fun getExpansion(id: String): Expansion {
    requestedIds += id
    return expansion.filterNotNull().first().getOrThrow()
  }

  val expansions = MutableStateFlow<Result<List<Expansion>>?>(null)
  override suspend fun getExpansions(): List<Expansion> {
    return expansions.filterNotNull().first().getOrThrow()
  }

  override suspend fun getExpansions(ptcgCodes: Set<String>): List<Expansion> {
    return getExpansions().filter { it.ptcgoCode in ptcgCodes }
  }

  override fun observeExpansions(): Flow<List<Expansion>> {
    return expansions.filterNotNull().map { it.getOrThrow() }
  }
}
