package app.deckbox.features.cards.api.user

import app.deckbox.core.cards.Card
import app.deckbox.core.cards.CardKey
import app.deckbox.core.games.Game
import kotlinx.coroutines.flow.Flow

/**
 * The cards of every game that the user marked. Design 0001, section 5.3.
 *
 * It reads the user database alone, so it works without the catalog and makes no request.
 */
interface FavoriteRepository {

  /** The marked cards of [game] in every language, the one marked last first. They have no prices. */
  fun observeFavorites(game: Game): Flow<List<Card>>

  fun observeFavoriteKeys(): Flow<Set<CardKey>>

  fun observeIsFavorite(key: CardKey): Flow<Boolean>

  /**
   * Marks [card], and keeps a snapshot of it if the user had none.
   *
   * @throws IllegalArgumentException if this build cannot read [card] and there is no snapshot of it
   */
  suspend fun add(card: Card)

  suspend fun remove(key: CardKey)
}
