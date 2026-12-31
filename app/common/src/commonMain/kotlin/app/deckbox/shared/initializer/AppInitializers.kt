package app.deckbox.shared.initializer

import app.deckbox.core.app.AppInitializer
import app.deckbox.core.session.UserSession
import app.deckbox.features.settings.api.SessionSettings
import app.deckbox.shared.di.UserComponentManager
import dev.zacsweers.metro.Inject

/**
 * Starts the user session, then runs every contributed [AppInitializer], highest [AppInitializer.priority] first.
 * Each app entry point calls this once, before it shows any UI.
 */
@Inject
class AppInitializers(
  private val userComponentManager: UserComponentManager,
  private val sessionSettings: SessionSettings,
  private val initializers: Set<AppInitializer>,
) {
  fun initialize() {
    userComponentManager.create(UserSession.Anonymous(id = sessionSettings.anonymousSessionId))
    initializers.sortedByDescending { it.priority }.forEach { it.onInitialize() }
  }
}
