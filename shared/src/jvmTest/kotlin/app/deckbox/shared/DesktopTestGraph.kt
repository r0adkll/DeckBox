package app.deckbox.shared

import app.deckbox.common.compose.imageloading.ImageCacheDirectory
import app.deckbox.core.di.ComponentHolder
import app.deckbox.core.session.UserSession
import app.deckbox.db.DesktopDatabaseFile
import com.slack.circuit.foundation.Circuit
import dev.zacsweers.metro.createGraphFactory
import java.io.File
import okio.Path.Companion.toOkioPath

/**
 * Builds the graph the way `desktopApp`'s `Main.kt` does and returns its [Circuit].
 *
 * This is the only test code that knows which DI framework is in use.
 */
fun createDesktopCircuit(databaseFile: File): Circuit {
  val applicationComponent = createGraphFactory<DesktopApplicationComponent.Factory>().create(
    DesktopDatabaseFile(databaseFile),
    ImageCacheDirectory(databaseFile.resolveSibling("images").toOkioPath()),
  )
  // What `initializers` does first. The rest would set process-wide state that AppInitializersTest checks.
  applicationComponent.userComponentManager.create(UserSession.Anonymous)
  return ComponentHolder.component<WindowComponent.Factory>().create().circuit
}

/** Runs the app initializers the way `desktopApp`'s `Main.kt` does. */
fun initializeDesktopApp(databaseFile: File, imageCacheDirectory: File) {
  createGraphFactory<DesktopApplicationComponent.Factory>().create(
    DesktopDatabaseFile(databaseFile),
    ImageCacheDirectory(imageCacheDirectory.toOkioPath()),
  ).initializers.initialize()
}
