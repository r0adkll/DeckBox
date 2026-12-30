package app.deckbox.shared.initializer

import app.deckbox.core.app.AppInitializer
import app.deckbox.core.session.UserSession
import app.deckbox.shared.di.UserComponentManager
import dev.zacsweers.metro.Inject

/**
 * Starts the user session, then runs every contributed [AppInitializer]. Each app entry point calls this once,
 * before it shows any UI.
 */
@Inject
class AppInitializers(
  private val userComponentManager: UserComponentManager,
  private val initializers: Set<AppInitializer>,
) {
  fun initialize() {
    userComponentManager.create(UserSession.Anonymous)
    initializers.forEach { it.onInitialize() }
  }
}
