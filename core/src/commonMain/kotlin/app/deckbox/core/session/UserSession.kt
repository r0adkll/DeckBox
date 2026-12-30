package app.deckbox.core.session

/**
 * Whose data [app.deckbox.core.di.UserScope] holds.
 *
 * Each user component is created with one session, and anything in `UserScope` can inject it.
 */
sealed class UserSession {

  /**
   * The only session until accounts exist.
   *
   * It carries no id yet, because nothing is stored per session. Designs 0001 (section 5) and 0005 (section 2)
   * key the user database and the per-user settings by a stored session id, which becomes a property here.
   */
  data object Anonymous : UserSession()
}
