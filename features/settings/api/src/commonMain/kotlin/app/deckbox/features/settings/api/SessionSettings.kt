package app.deckbox.features.settings.api

/**
 * The id of the anonymous user session, kept in the app-wide store.
 *
 * It names what one session stores: the per-user settings keys, and the user database of design 0001. Losing it
 * would orphan both, so unlike the other settings it cannot be reset.
 */
interface SessionSettings {

  /** Created and stored the first time it is read, and the same from then on. */
  val anonymousSessionId: String
}
