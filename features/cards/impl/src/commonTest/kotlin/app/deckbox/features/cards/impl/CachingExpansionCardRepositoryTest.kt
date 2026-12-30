package app.deckbox.features.cards.impl

import app.deckbox.common.test.coroutines.asTestDispatcherProvider
import app.deckbox.common.test.db.testDb
import app.deckbox.common.test.fixtures.testCard
import app.deckbox.common.test.fixtures.testExpansion
import app.deckbox.core.model.Card
import app.deckbox.core.model.Expansion
import app.deckbox.features.cards.impl.db.SqlDelightCardDao
import app.deckbox.network.PagedResponse
import app.deckbox.network.PokemonTcgApi
import assertk.assertThat
import assertk.assertions.containsExactly
import kotlin.test.Test

class CachingExpansionCardRepositoryTest {

  /** The client skips cards it cannot read, so an expansion can hold fewer cards than its total. */
  @Test
  fun returnsTheCardsWhenThereAreFewerThanTheExpansionTotal() = testDb { db ->
    val expansion = testExpansion("sv3").copy(total = 2)
    val card = testCard("sv3-1").copy(expansion = expansion)
    val repository = CachingExpansionCardRepository(
      api = CardsApi(listOf(card)),
      db = SqlDelightCardDao(db, asTestDispatcherProvider()),
    )

    assertThat(repository.getCards(expansion)).containsExactly(card)
  }

  private class CardsApi(private val cards: List<Card>) : PokemonTcgApi {
    override suspend fun getCards(filters: Map<String, String>?): Result<PagedResponse<Card>> =
      Result.success(PagedResponse(cards, page = 1, pageSize = 250, count = cards.size, totalCount = cards.size))

    override suspend fun getCard(id: String): Result<Card> = error("Not used")
    override suspend fun getExpansion(id: String): Result<Expansion> = error("Not used")
    override suspend fun getExpansions(): Result<List<Expansion>> = error("Not used")
    override suspend fun getExpansions(ptcgCodes: Set<String>): Result<List<Expansion>> = error("Not used")
    override suspend fun getRarities(): Result<List<String>> = error("Not used")
    override suspend fun getSubtypes(): Result<List<String>> = error("Not used")
  }
}
