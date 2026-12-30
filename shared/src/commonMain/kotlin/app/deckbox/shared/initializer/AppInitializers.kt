package app.deckbox.shared.initializer

import app.deckbox.core.app.AppInitializer
import me.tatarka.inject.annotations.Inject

/** Runs every contributed [AppInitializer]. Each app entry point calls this once, before it shows any UI. */
@Inject
class AppInitializers(
  private val initializers: Set<AppInitializer>,
) {
  fun initialize() {
    initializers.forEach { it.onInitialize() }
  }
}
