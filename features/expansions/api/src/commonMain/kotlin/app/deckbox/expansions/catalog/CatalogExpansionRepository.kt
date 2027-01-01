package app.deckbox.expansions.catalog

import app.deckbox.core.cards.Expansion
import app.deckbox.core.cards.ExpansionKey
import app.deckbox.core.catalog.CatalogMode
import app.deckbox.core.catalog.Stored
import app.deckbox.core.games.Game
import kotlinx.coroutines.flow.Flow

/**
 * The expansions of every game, from the catalog database, fetched when they are not in it. Design 0001, section 8.
 *
 * What is stored is emitted at once. In [CatalogMode.Backend] it is fetched again behind that when it is stale; in
 * [CatalogMode.Direct] never, so a screen offers [refreshExpansions].
 *
 * A flow fails with the request's own error when there is nothing stored to show. A failed fetch behind stored values
 * is silent, and changes none of them.
 */
interface CatalogExpansionRepository {

  /**
   * Every expansion, newest first.
   *
   * @param language a lower-case code, such as `en` or `ja`
   */
  fun observeExpansions(game: Game, language: String): Flow<Stored<List<Expansion>>>

  /** What is stored of [observeExpansions], or null while the list was never fetched. Never makes a request. */
  fun observeStoredExpansions(game: Game, language: String): Flow<Stored<List<Expansion>>?>

  /** One expansion. [refreshExpansions] refreshes it too. */
  fun observeExpansion(key: ExpansionKey): Flow<Stored<Expansion>>

  /**
   * Fetches the list however fresh it is. In [CatalogMode.Direct] that spends the user's credits. It is carried out even
   * if the caller is cancelled, so that asking again does not spend a request twice.
   */
  suspend fun refreshExpansions(game: Game, language: String): Result<Unit>
}
