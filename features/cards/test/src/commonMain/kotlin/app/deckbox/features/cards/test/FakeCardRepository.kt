package app.deckbox.features.cards.test

import app.deckbox.core.cards.Stacked
import app.deckbox.core.model.Card
import app.deckbox.features.cards.api.CardRepository
import app.deckbox.features.cards.api.model.CardQuery
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/**
 * Serves whatever a test sets, and records favorite changes in [favoriteInvocations] without applying
 * them. Each flow is null until a test sets it, so flows emit nothing and [getCard] suspends; a failure
 * is thrown to the caller or collector. The lookups by a list of ids are not faked yet and fail when
 * called.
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

  /**
   * A success of null is a card that does not exist.
   */
  val card = MutableStateFlow<Result<Card?>?>(null)
  val requestedCardIds = mutableListOf<String>()
  override suspend fun getCard(id: String): Card? {
    requestedCardIds += id
    return card.filterNotNull().first().getOrThrow()
  }

  /**
   * Answers every [CardQuery]. It can suspend to keep a query loading, or throw to fail it.
   */
  var onQuery: suspend (CardQuery) -> List<Card> = { emptyList() }
  val queries = mutableListOf<CardQuery>()
  override suspend fun getCards(query: CardQuery): List<Card> {
    queries += query
    return onQuery(query)
  }

  val favoriteInvocations = mutableListOf<Favorite>()
  override suspend fun favorite(id: String, favorited: Boolean) {
    favoriteInvocations += Favorite(id, favorited)
  }

  val favorites = MutableStateFlow<Map<String, Boolean>?>(null)
  override fun observeFavorites(): Flow<Map<String, Boolean>> = favorites.filterNotNull()
  override fun observeFavorite(id: String): Flow<Boolean> = observeFavorites().map { it[id] ?: false }

  val favoriteCards = MutableStateFlow<Result<List<Card>>?>(null)
  override fun observeCardsForFavorites(): Flow<List<Card>> {
    return favoriteCards.filterNotNull().map { it.getOrThrow() }
  }

  override suspend fun getCards(vararg id: String): List<Card> = notFaked()
  override suspend fun getCards(ids: List<String>): List<Card> = notFaked()
  override fun observeCards(ids: List<String>): Flow<List<Card>> = notFaked()

  private fun notFaked(): Nothing = error("Not faked")

  data class Favorite(val id: String, val favorited: Boolean)
}
