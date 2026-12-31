package app.deckbox.features.settings.api

/** The part of the preferences that belongs to user sessions. */
interface UserSettingsStore {

  /**
   * Removes every setting of the session with this [sessionId], including ones this build does not know. Other
   * sessions and the app-wide settings, the session id among them, stay. Observers receive the defaults.
   */
  fun clear(sessionId: String)
}
