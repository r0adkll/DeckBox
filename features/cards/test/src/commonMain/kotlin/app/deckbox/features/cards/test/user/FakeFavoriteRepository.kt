package app.deckbox.features.cards.test.user

import app.deckbox.core.cards.Card
import app.deckbox.core.cards.CardKey
import app.deckbox.core.games.Game
import app.deckbox.features.cards.api.user.FavoriteRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/** Keeps the marks in memory, the newest first. */
class FakeFavoriteRepository : FavoriteRepository {

  val favorites = MutableStateFlow<List<Card>>(emptyList())

  override fun observeFavorites(game: Game): Flow<List<Card>> =
    favorites.map { cards -> cards.filter { it.key.game == game } }

  override fun observeFavoriteKeys(): Flow<Set<CardKey>> = favorites.map { cards -> cards.map { it.key }.toSet() }
  override fun observeIsFavorite(key: CardKey): Flow<Boolean> = observeFavoriteKeys().map { key in it }

  override suspend fun add(card: Card) {
    favorites.update { cards -> if (cards.any { it.key == card.key }) cards else listOf(card) + cards }
  }

  override suspend fun remove(key: CardKey) {
    favorites.update { cards -> cards.filterNot { it.key == key } }
  }
}
