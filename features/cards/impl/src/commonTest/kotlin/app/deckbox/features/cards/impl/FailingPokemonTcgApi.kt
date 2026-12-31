package app.deckbox.features.cards.impl

import app.deckbox.core.model.Card
import app.deckbox.core.model.Expansion
import app.deckbox.network.PagedResponse
import app.deckbox.network.PokemonTcgApi

/** Fails every request, as the real client does when the API is down. */
internal class FailingPokemonTcgApi : PokemonTcgApi {
  override suspend fun getCard(id: String): Result<Card> = failure()
  override suspend fun getCards(filters: Map<String, String>?): Result<PagedResponse<Card>> = failure()
  override suspend fun getExpansion(id: String): Result<Expansion> = failure()
  override suspend fun getExpansions(): Result<List<Expansion>> = failure()
  override suspend fun getExpansions(ptcgCodes: Set<String>): Result<List<Expansion>> = failure()
  override suspend fun getRarities(): Result<List<String>> = failure()
  override suspend fun getSubtypes(): Result<List<String>> = failure()

  private fun <T> failure(): Result<T> = Result.failure(IllegalStateException("failed to load"))
}
