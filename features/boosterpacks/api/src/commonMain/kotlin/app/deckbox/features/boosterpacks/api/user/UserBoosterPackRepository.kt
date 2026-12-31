package app.deckbox.features.boosterpacks.api.user

import app.deckbox.core.cards.Card
import app.deckbox.core.cards.CardKey
import app.deckbox.core.decks.BoosterPack
import app.deckbox.core.games.Game
import app.deckbox.core.model.Stacked
import app.deckbox.core.pricing.PriceRefresh
import app.deckbox.core.pricing.Valuation
import kotlinx.coroutines.flow.Flow

/**
 * The user's booster packs of every game. Design 0001, section 5.3. Nothing uses it until the switch-over (#440).
 *
 * It reads the snapshots in the user database, so a pack opens without the catalog. Only [refreshPrices] makes a
 * request.
 *
 * A write returns once it is stored, and is carried out even if the caller is cancelled. One that arrives while the
 * user's data is being deleted fails and is not retried. A write that changes nothing, or to a pack that is neither
 * stored nor a draft, stores nothing and returns false. So a draft stays one until something in it changes.
 */
interface UserBoosterPackRepository {

  /** Every stored pack, the last changed first. */
  fun observeBoosterPacks(): Flow<List<BoosterPackSummary>>

  /** The pack, stored or a draft, or null if there is none. */
  fun observeBoosterPack(id: String): Flow<BoosterPack?>

  /** The pack's cards, in the order they were added and without prices. Empty if there is no such pack. */
  fun observeCards(id: String): Flow<List<Stacked<Card>>>

  /** What the cards are worth at the stored prices. A card that the catalog does not have counts as not loaded. */
  fun observeValue(id: String): Flow<Valuation>

  /**
   * Whether the prices behind [observeValue] want a refresh, and in direct mode what it costs. Never makes a request.
   *
   * A builder reads it when it opens, and calls [refreshPrices] by itself only for [PriceRefresh.Automatic].
   *
   * A card that was reported missing is not asked for again until the app restarts or a later response has it. Until
   * then [observeValue] can count cards as not loaded while this is [PriceRefresh.None].
   */
  fun observePriceRefresh(id: String): Flow<PriceRefresh>

  /**
   * Fetches the prices that were never fetched or are stale, with one request for every 100 cards of a language and
   * never card by card. [observeValue] follows as they are stored. If it fails, the stored prices stay.
   *
   * It makes no request if [observePriceRefresh] is [PriceRefresh.None]. In direct mode call it only when the user
   * asked.
   */
  suspend fun refreshPrices(id: String): Result<Unit>

  /**
   * Starts a pack and returns its id. It is kept in memory, and stored by the first change to it, so that opening the
   * builder and leaving again does not leave an empty pack behind.
   */
  fun createDraft(game: Game): String

  /** Drops every draft, for "Delete my data" (design 0007, section 8). */
  fun clearDrafts()

  suspend fun rename(id: String, name: String): Boolean

  /**
   * Adds [cards], on top of the copies the pack has, and keeps snapshots of those the user did not have yet.
   *
   * @throws IllegalArgumentException if a card is of another game, its count is not positive, or this build cannot read
   * it and there is no snapshot of it. Nothing is added.
   */
  suspend fun addCards(id: String, cards: List<Stacked<Card>>): Boolean

  /**
   * Removes [count] copies of a card, or all of them if the pack has no more.
   *
   * @throws IllegalArgumentException if [count] is not positive
   */
  suspend fun removeCopies(id: String, card: CardKey, count: Int = 1): Boolean

  /** Copies a stored pack with its cards and returns the new id, or null if there is no such pack. */
  suspend fun duplicate(id: String): String?

  suspend fun delete(id: String)
}
