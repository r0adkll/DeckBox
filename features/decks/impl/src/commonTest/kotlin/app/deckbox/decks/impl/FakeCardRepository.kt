package app.deckbox.decks.impl

import app.deckbox.core.cards.Stacked
import app.deckbox.core.model.Card
import app.deckbox.features.cards.api.CardRepository
import app.deckbox.features.cards.api.model.CardQuery
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

/**
 * Serves [catalog] by id and [decks] by deck id. Everything else is unused by the code under test.
 */
internal class FakeCardRepository(
  private val catalog: List<Card> = emptyList(),
  private val decks: Map<String, List<Stacked<Card>>> = emptyMap(),
  private val getByIds: (List<String>) -> List<Card> = { ids -> catalog.filter { it.id in ids } },
) : CardRepository {

  val requestedIds = mutableListOf<List<String>>()

  override suspend fun getCards(ids: List<String>): List<Card> {
    requestedIds += ids
    return getByIds(ids)
  }

  override fun observeCardsForDeck(deckId: String): Flow<List<Stacked<Card>>> = flowOf(decks.getValue(deckId))

  override suspend fun getCard(id: String): Card? = notFaked()
  override suspend fun getCards(vararg id: String): List<Card> = notFaked()
  override suspend fun getCards(query: CardQuery): List<Card> = notFaked()
  override suspend fun favorite(id: String, favorited: Boolean) = notFaked()
  override fun observeFavorites(): Flow<Map<String, Boolean>> = notFaked()
  override fun observeFavorite(id: String): Flow<Boolean> = notFaked()
  override fun observeCards(ids: List<String>): Flow<List<Card>> = notFaked()
  override fun observeCardsForBoosterPack(packId: String): Flow<List<Stacked<Card>>> = notFaked()
  override fun observeCardsForFavorites(): Flow<List<Card>> = notFaked()

  private fun notFaked(): Nothing = error("Not faked")
}
