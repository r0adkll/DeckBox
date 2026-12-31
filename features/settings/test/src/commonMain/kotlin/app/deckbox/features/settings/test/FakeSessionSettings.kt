package app.deckbox.features.settings.test

import app.deckbox.features.settings.api.SessionSettings

/** [SessionSettings] with a fixed id. */
class FakeSessionSettings(
  override val anonymousSessionId: String = "test-session",
) : SessionSettings
