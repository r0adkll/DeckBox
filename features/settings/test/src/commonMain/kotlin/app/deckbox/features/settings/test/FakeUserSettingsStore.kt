package app.deckbox.features.settings.test

import app.deckbox.features.settings.api.UserSettingsStore

/** Records the sessions whose settings were removed. */
class FakeUserSettingsStore : UserSettingsStore {

  val clearedSessionIds = mutableListOf<String>()

  override fun clear(sessionId: String) {
    clearedSessionIds += sessionId
  }
}
