package app.deckbox.features.cards.test

import app.deckbox.core.model.Card
import app.deckbox.core.model.Stacked
import app.deckbox.features.cards.api.CardRepository
import app.deckbox.features.cards.api.model.CardQuery
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map

/**
 * Serves the cards of decks and booster packs from [deckCards] and [boosterPackCards]. Each is null
 * until a test sets it, so nothing is emitted; a failure is thrown to the collector. The rest of the
 * interface is not faked yet and fails when called.
 */
class FakeCardRepository : CardRepository {

  val deckCards = MutableStateFlow<Result<List<Stacked<Card>>>?>(null)
  val observedDeckIds = mutableListOf<String>()
  override fun observeCardsForDeck(deckId: String): Flow<List<Stacked<Card>>> {
    observedDeckIds += deckId
    return deckCards.filterNotNull().map { it.getOrThrow() }
  }

  val boosterPackCards = MutableStateFlow<Result<List<Stacked<Card>>>?>(null)
  val observedBoosterPackIds = mutableListOf<String>()
  override fun observeCardsForBoosterPack(packId: String): Flow<List<Stacked<Card>>> {
    observedBoosterPackIds += packId
    return boosterPackCards.filterNotNull().map { it.getOrThrow() }
  }

  override suspend fun getCard(id: String): Card? = notFaked()
  override suspend fun getCards(vararg id: String): List<Card> = notFaked()
  override suspend fun getCards(ids: List<String>): List<Card> = notFaked()
  override suspend fun getCards(query: CardQuery): List<Card> = notFaked()
  override suspend fun favorite(id: String, favorited: Boolean) = notFaked()
  override fun observeFavorites(): Flow<Map<String, Boolean>> = notFaked()
  override fun observeFavorite(id: String): Flow<Boolean> = notFaked()
  override fun observeCards(ids: List<String>): Flow<List<Card>> = notFaked()
  override fun observeCardsForFavorites(): Flow<List<Card>> = notFaked()

  private fun notFaked(): Nothing = error("Not faked")
}
