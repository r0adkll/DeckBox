package app.deckbox.shared

import app.deckbox.common.compose.imageloading.ImageCacheDirectory
import app.deckbox.core.di.ComponentHolder
import app.deckbox.core.games.Game
import app.deckbox.core.session.UserSession
import app.deckbox.db.DesktopDatabaseFile
import app.deckbox.games.api.GameDefinition
import app.deckbox.games.api.ui.GameUi
import com.slack.circuit.foundation.Circuit
import dev.zacsweers.metro.createGraphFactory
import java.io.File
import okio.Path.Companion.toOkioPath

/**
 * Builds the graph the way `:app:desktop`'s `Main.kt` does and returns its [Circuit].
 *
 * This file is the only test code that knows which DI framework is in use.
 */
fun createDesktopCircuit(databaseFile: File): Circuit = createDesktopWindow(databaseFile).circuit

/** Builds the graph and one window's component in it. */
fun createDesktopWindow(databaseFile: File): WindowComponent {
  val applicationComponent = createDesktopGraph(databaseFile)
  // What `initializers` does first. The rest would set process-wide state that AppInitializersTest checks.
  applicationComponent.userComponentManager.create(UserSession.Anonymous(id = "test-session"))
  return ComponentHolder.component<WindowComponent.Factory>().create()
}

/** Builds the graph the same way and returns the games in it. */
fun createDesktopGameDefinitions(databaseFile: File): Map<Game, GameDefinition> =
  createDesktopGraph(databaseFile).gameDefinitions

fun createDesktopGameUis(databaseFile: File): Map<Game, GameUi> = createDesktopGraph(databaseFile).gameUis

private fun createDesktopGraph(databaseFile: File): DesktopApplicationComponent =
  createGraphFactory<DesktopApplicationComponent.Factory>().create(
    DesktopDatabaseFile(databaseFile),
    ImageCacheDirectory(databaseFile.resolveSibling("images").toOkioPath()),
  )

/** Runs the app initializers the way `:app:desktop`'s `Main.kt` does. */
fun initializeDesktopApp(databaseFile: File, imageCacheDirectory: File) {
  createGraphFactory<DesktopApplicationComponent.Factory>().create(
    DesktopDatabaseFile(databaseFile),
    ImageCacheDirectory(imageCacheDirectory.toOkioPath()),
  ).initializers.initialize()
}
