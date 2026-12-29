package app.deckbox.decks.impl

import app.deckbox.core.model.Expansion
import app.deckbox.expansions.ExpansionsRepository
import kotlinx.coroutines.flow.Flow

internal class FakeExpansionsRepository(
  private val getByCodes: (Set<String>) -> List<Expansion>,
) : ExpansionsRepository {

  constructor(vararg expansions: Expansion) : this({ expansions.toList() })

  override suspend fun getExpansions(ptcgCodes: Set<String>): List<Expansion> = getByCodes(ptcgCodes)

  override suspend fun getExpansion(id: String): Expansion = error("Not faked")
  override suspend fun getExpansions(): List<Expansion> = error("Not faked")
  override fun observeExpansions(): Flow<List<Expansion>> = error("Not faked")
}
