package app.deckbox.shared

import app.deckbox.common.compose.imageloading.ImageCacheDirectory
import app.deckbox.db.DesktopDatabaseFile
import com.slack.circuit.foundation.Circuit
import java.io.File
import kotlininject.merge.app.deckbox.shared.createMergedDesktopApplicationComponent
import okio.Path.Companion.toOkioPath

/**
 * Builds the graph the way `desktopApp`'s `Main.kt` does and returns its [Circuit].
 *
 * This is the only test code that knows which DI framework is in use.
 */
@Suppress("CAST_NEVER_SUCCEEDS", "UNCHECKED_CAST", "USELESS_CAST", "KotlinRedundantDiagnosticSuppress")
fun createDesktopCircuit(databaseFile: File): Circuit {
  val applicationComponent = DesktopApplicationComponent.createMergedDesktopApplicationComponent(
    DesktopDatabaseFile(databaseFile),
    ImageCacheDirectory(databaseFile.resolveSibling("images").toOkioPath()),
  )
  val windowComponent = applicationComponent.createWindowComponent() as WindowComponent
  return windowComponent.circuit
}

/** Runs the app initializers the way `desktopApp`'s `Main.kt` does. */
fun initializeDesktopApp(databaseFile: File, imageCacheDirectory: File) {
  DesktopApplicationComponent.createMergedDesktopApplicationComponent(
    DesktopDatabaseFile(databaseFile),
    ImageCacheDirectory(imageCacheDirectory.toOkioPath()),
  ).initializers.initialize()
}
