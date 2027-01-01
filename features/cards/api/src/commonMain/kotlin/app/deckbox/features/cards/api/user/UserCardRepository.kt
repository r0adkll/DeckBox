package app.deckbox.features.cards.api.user

import app.deckbox.core.cards.Card
import app.deckbox.core.cards.CardKey
import kotlinx.coroutines.flow.Flow

/**
 * The snapshots of the cards in the user's decks, booster packs, collection and favorites. Design 0001, section 5.2.
 * Only [keepCurrent] is used until the switch-over (#440).
 */
interface UserCardRepository {

  /** The snapshot of [key], without prices, or null if the user does not have the card. Never makes a request. */
  fun observeCard(key: CardKey): Flow<Card?>

  /**
   * Looks after the snapshots for the rest of the session. Call it once at app start; more calls do nothing.
   *
   * - What the user deleted is removed for good, with the snapshots that nothing refers to any more.
   * - Snapshots that this build cannot read are replaced from the catalog database. Those it does not have are fetched
   *   together, once, and only in backend mode: in direct mode a request costs the user a credit.
   * - From now on, a card that is fetched for any reason also replaces its snapshot.
   *
   * Nothing here is retried, and a failure is only logged. The next app start tries again.
   */
  fun keepCurrent()
}
