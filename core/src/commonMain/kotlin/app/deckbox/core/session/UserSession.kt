package app.deckbox.core.session

/**
 * Whose data [app.deckbox.core.di.UserScope] holds.
 *
 * Each user component is created with one session, and anything in `UserScope` can inject it.
 */
sealed class UserSession {

  /** Names what is stored for this session: the per-user settings, and the user database of design 0001. */
  abstract val id: String

  /** The only session until accounts exist. Its [id] is created on first launch and stored in the app-wide settings. */
  data class Anonymous(override val id: String) : UserSession()
}
