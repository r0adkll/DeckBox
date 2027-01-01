package app.deckbox.shared

import app.deckbox.common.compose.imageloading.ImageCacheDirectory
import app.deckbox.core.di.ComponentHolder
import app.deckbox.core.games.Game
import app.deckbox.core.session.UserSession
import app.deckbox.db.catalog.DesktopCatalogDirectory
import app.deckbox.db.user.DesktopUserDatabaseDirectory
import app.deckbox.games.api.GameDefinitions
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
fun createDesktopCircuit(directory: File): Circuit = createDesktopWindow(directory).circuit

/** Builds the graph and one window's component in it. */
fun createDesktopWindow(directory: File): WindowComponent {
  val applicationComponent = createDesktopGraph(directory)
  // What `initializers` does first. The rest would set process-wide state that AppInitializersTest checks.
  applicationComponent.userComponentManager.create(UserSession.Anonymous(id = "test-session"))
  return ComponentHolder.component<WindowComponent.Factory>().create()
}

/** Builds the graph the same way and returns the games in it. */
fun createDesktopGameDefinitions(directory: File): GameDefinitions =
  createDesktopGraph(directory).gameDefinitions

fun createDesktopGameUis(directory: File): Map<Game, GameUi> = createDesktopGraph(directory).gameUis

/** Builds the graph with all its files in [directory], the test's own. */
fun createDesktopGraph(
  directory: File,
  imageCacheDirectory: File = File(directory, "images"),
): DesktopApplicationComponent = createGraphFactory<DesktopApplicationComponent.Factory>().create(
  DesktopCatalogDirectory(directory),
  DesktopUserDatabaseDirectory(directory),
  ImageCacheDirectory(imageCacheDirectory.toOkioPath()),
)

/** Runs the app initializers the way `:app:desktop`'s `Main.kt` does. */
fun initializeDesktopApp(directory: File, imageCacheDirectory: File): DesktopApplicationComponent =
  createDesktopGraph(directory, imageCacheDirectory).also { it.initializers.initialize() }
