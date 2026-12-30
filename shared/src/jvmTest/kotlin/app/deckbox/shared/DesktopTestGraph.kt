package app.deckbox.shared

import app.deckbox.db.DesktopDatabaseFile
import com.slack.circuit.foundation.Circuit
import java.io.File
import kotlininject.merge.app.deckbox.shared.createMergedDesktopApplicationComponent

/**
 * Builds the graph the way `desktopApp`'s `Main.kt` does and returns its [Circuit].
 *
 * This is the only test code that knows which DI framework is in use.
 */
@Suppress("CAST_NEVER_SUCCEEDS", "UNCHECKED_CAST", "USELESS_CAST", "KotlinRedundantDiagnosticSuppress")
fun createDesktopCircuit(databaseFile: File): Circuit {
  val applicationComponent = DesktopApplicationComponent.createMergedDesktopApplicationComponent(
    DesktopDatabaseFile(databaseFile),
  )
  val windowComponent = applicationComponent.createWindowComponent() as WindowComponent
  return windowComponent.circuit
}

/** Runs the app initializers the way `desktopApp`'s `Main.kt` does. */
fun initializeDesktopApp(databaseFile: File) {
  DesktopApplicationComponent.createMergedDesktopApplicationComponent(DesktopDatabaseFile(databaseFile))
    .initializers
    .initialize()
}
