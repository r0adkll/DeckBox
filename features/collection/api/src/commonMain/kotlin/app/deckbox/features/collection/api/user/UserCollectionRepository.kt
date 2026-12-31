package app.deckbox.features.collection.api.user

import app.deckbox.core.cards.Card
import app.deckbox.core.cards.CardKey
import app.deckbox.core.cards.ExpansionKey
import kotlinx.coroutines.flow.Flow

/**
 * The cards of every game that the user owns, per variant and optionally per condition or grade. Design 0001, section
 * 5.3. Nothing uses it until the switch-over (#440).
 *
 * It reads the user database alone, so it works without the catalog and makes no request. There is no collection value
 * yet (design 0004, "Deferred to the Phase 5 pricing design").
 *
 * A write that arrives while the user's data is being deleted fails and is not retried.
 */
interface UserCollectionRepository {

  /** The variants of [card] that the user owns: the card's own in its order, then the unrecognized ones by name. */
  fun observeCard(card: CardKey): Flow<List<CollectedVariant>>

  /** The number of copies of each owned card. */
  fun observeCounts(): Flow<Map<CardKey, Int>>

  /**
   * How much the user owns of each expansion. A card counts towards the one it names as its own. How many cards an
   * expansion has is in the catalog.
   */
  fun observeExpansionCounts(): Flow<Map<ExpansionKey, CollectedCount>>

  /**
   * Adds copies with no condition and no grade, and keeps a snapshot of [card] if the user had none.
   *
   * @throws IllegalArgumentException if [count] is not positive, or this build cannot read [card] and there is no
   * snapshot of it
   */
  suspend fun quickAdd(card: Card, variant: String, count: Int = 1)

  /**
   * Removes copies with no condition and no grade.
   *
   * @return false, with nothing changed, if there are fewer than [count]
   */
  suspend fun quickRemove(card: CardKey, variant: String, count: Int = 1): Boolean

  /**
   * Removes copies of one entry.
   *
   * @return false, with nothing changed, if there is no such entry or it has fewer than [count]
   */
  suspend fun remove(entryId: String, count: Int = 1): Boolean

  /**
   * Moves copies of one entry to the entry with [condition]: NM, LP, MP, HP or DM.
   *
   * @return false, with nothing changed, if there is no such entry or it has fewer than [count]
   */
  suspend fun refineToCondition(entryId: String, count: Int, condition: String): Boolean

  /**
   * Moves copies of one entry to the entry with [grade] by [company], which has no condition.
   *
   * @return false, with nothing changed, if there is no such entry or it has fewer than [count]
   */
  suspend fun refineToGrade(entryId: String, count: Int, company: String, grade: String): Boolean
}
