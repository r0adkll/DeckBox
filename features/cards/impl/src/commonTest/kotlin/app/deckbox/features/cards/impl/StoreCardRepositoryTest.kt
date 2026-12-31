package app.deckbox.features.cards.impl

import app.deckbox.common.test.coroutines.asTestDispatcherProvider
import app.deckbox.common.test.db.testDb
import app.deckbox.common.test.fixtures.testCard
import app.deckbox.features.cards.api.model.CardQuery
import app.deckbox.features.cards.impl.db.SqlDelightCardDao
import app.deckbox.network.PagedResponse
import assertk.assertFailure
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.hasMessage
import assertk.assertions.isEmpty
import kotlin.test.Test

class StoreCardRepositoryTest {

  private val card = testCard("base1-4")

  @Test
  fun cardsByIdAreTheSavedOnesWhenTheFetchFails() = testDb { db ->
    val dao = SqlDelightCardDao(db, asTestDispatcherProvider())
    val repository = StoreCardRepository(FailingPokemonTcgApi(), dao, asTestDispatcherProvider())
    dao.insert(card)

    assertThat(repository.getCards(listOf("base1-4", "base1-5"))).containsExactly(card)
    assertThat(repository.getCards(listOf("base1-5"))).isEmpty()
  }

  @Test
  fun queriesReturnTheSavedCardsWhenTheFetchFails() = testDb { db ->
    val dao = SqlDelightCardDao(db, asTestDispatcherProvider())
    val query = CardQuery(query = "charizard")
    dao.insert(query, PagedResponse(listOf(card), page = 1, pageSize = 250, count = 1, totalCount = 1))

    val repository = StoreCardRepository(FailingPokemonTcgApi(), dao, asTestDispatcherProvider())

    assertThat(repository.getCards(query)).containsExactly(card)
  }

  @Test
  fun queriesFailWhenNothingIsSavedAndTheFetchFails() = testDb { db ->
    val dao = SqlDelightCardDao(db, asTestDispatcherProvider())
    val repository = StoreCardRepository(FailingPokemonTcgApi(), dao, asTestDispatcherProvider())

    assertFailure { repository.getCards(CardQuery(query = "charizard")) }.hasMessage("failed to load")
  }
}
