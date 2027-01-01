package app.deckbox.features.decks.api.user

import app.deckbox.core.cards.Card
import app.deckbox.core.cards.CardKey
import app.deckbox.core.cards.Stacked
import app.deckbox.core.decks.Deck
import app.deckbox.core.decks.DeckContents
import app.deckbox.core.games.Game
import app.deckbox.core.pricing.PriceRefresh
import app.deckbox.core.pricing.Valuation
import app.deckbox.games.api.Validation
import kotlinx.coroutines.flow.Flow

/**
 * The user's decks of every game. Design 0001, sections 5.2 and 5.3. The deck list, the
 * deck picker and the builder use it. Import and export move to it later in #440.
 *
 * It reads the snapshots in the user database, so a deck opens without the catalog. Only [refreshPrices] makes a
 * request.
 *
 * A write returns once it is stored, and is carried out even if the caller is cancelled. One that arrives while the
 * user's data is being deleted fails and is not retried. A write that changes nothing, or to a deck that is neither
 * stored nor a draft, stores nothing and returns false. So a draft stays one until something in it changes.
 */
interface UserDeckRepository {

  /** Every stored deck, the last changed first. */
  fun observeDecks(): Flow<List<DeckSummary>>

  /** The deck, stored or a draft, or null if there is none. */
  fun observeDeck(deckId: String): Flow<Deck?>

  /** The deck's cards by board, in the order they were added and without prices, or null if there is no such deck. */
  fun observeContents(deckId: String): Flow<DeckContents?>

  /** The deck checked against its game's rules and its own format, or null if there is no such deck. */
  fun observeValidation(deckId: String): Flow<Validation?>

  /**
   * The deck checked once for each of [formats], whatever its own is, or null if there is no such deck. A null format
   * checks construction only. [observeFormatTag] turns them into the deck's format tag.
   *
   * Results are kept in memory until the deck or one of its cards changes.
   */
  fun observeValidations(deckId: String, formats: Set<String?>): Flow<Map<String?, Validation>?>

  /**
   * What the cards of every board are worth at the stored prices. A card that the catalog does not have counts as not
   * loaded.
   */
  fun observeValue(deckId: String): Flow<Valuation>

  /**
   * Whether the prices behind [observeValue] want a refresh, and in direct mode what it costs. Never makes a request.
   *
   * A builder reads it when it opens, and calls [refreshPrices] by itself only for [PriceRefresh.Automatic].
   *
   * A card that was reported missing is not asked for again until the app restarts or a later response has it. Until
   * then [observeValue] can count cards as not loaded while this is [PriceRefresh.None].
   */
  fun observePriceRefresh(deckId: String): Flow<PriceRefresh>

  /**
   * Fetches the prices that were never fetched or are stale, with one request for every 100 cards of a language and
   * never card by card. [observeValue] follows as they are stored. If it fails, the stored prices stay.
   *
   * It makes no request if [observePriceRefresh] is [PriceRefresh.None]. In direct mode call it only when the user
   * asked.
   */
  suspend fun refreshPrices(deckId: String): Result<Unit>

  /**
   * Starts a deck and returns its id. It is kept in memory, and stored by the first change to it, so that opening the
   * builder and leaving again does not leave an empty deck behind.
   */
  fun createDraft(game: Game): String

  /** Drops every draft, for "Delete my data" (design 0007, section 8). */
  fun clearDrafts()

  /** Stores the name, description, tags and format of what [change] returns. The rest of it is ignored. */
  suspend fun edit(deckId: String, change: (Deck) -> Deck): Boolean

  /**
   * Adds [cards] to a board, on top of the copies it has, and keeps snapshots of those the user did not have yet.
   *
   * @throws IllegalArgumentException if a card is of another game, its count is not positive, or this build cannot read
   * it and there is no snapshot of it. Nothing is added.
   */
  suspend fun addCards(deckId: String, cards: List<Stacked<Card>>, board: String = MAIN_BOARD): Boolean

  /**
   * Adds the cards of a booster pack to a board. Also returns false if there is no such pack.
   *
   * @throws IllegalArgumentException if the pack is of another game
   */
  suspend fun addBoosterPack(deckId: String, boosterPackId: String, board: String = MAIN_BOARD): Boolean

  /**
   * Removes [count] copies of a card from a board, or all of them if it has no more.
   *
   * @throws IllegalArgumentException if [count] is not positive
   */
  suspend fun removeCopies(deckId: String, card: CardKey, count: Int = 1, board: String = MAIN_BOARD): Boolean

  /** Removes every copy of a card from a board. */
  suspend fun removeCard(deckId: String, card: CardKey, board: String = MAIN_BOARD): Boolean

  /** Stores a new deck with these [cards] and returns its id. It fails as [addCards] does. */
  suspend fun import(game: Game, name: String, cards: List<Stacked<Card>>): String

  /** Copies a stored deck with its cards and returns the new id, or null if there is no such deck. */
  suspend fun duplicate(deckId: String): String?

  suspend fun delete(deckId: String)

  companion object {
    /** The board every game has. The others are in the game's definition. */
    const val MAIN_BOARD = "main"
  }
}
