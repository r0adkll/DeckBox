package app.deckbox.features.settings.api

/**
 * The id of the anonymous user session, kept in the app-wide store.
 *
 * It names what one session stores: the per-user settings keys, and the user database of design 0001. Losing it
 * would orphan both, so unlike the other settings it cannot be reset.
 */
interface SessionSettings {

  /**
   * Created the first time it is read, and the same from then on. It is saved durably before that first read
   * returns, so whatever is named by it can be created straight away.
   */
  val anonymousSessionId: String
}
