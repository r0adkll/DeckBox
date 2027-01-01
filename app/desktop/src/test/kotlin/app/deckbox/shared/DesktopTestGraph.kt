package app.deckbox.shared

import app.deckbox.common.compose.imageloading.ImageCacheDirectory
import app.deckbox.core.di.ComponentHolder
import app.deckbox.core.games.Game
import app.deckbox.core.session.UserSession
import app.deckbox.db.DesktopDatabaseFile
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
fun createDesktopCircuit(databaseFile: File): Circuit = createDesktopWindow(databaseFile).circuit

/** Builds the graph and one window's component in it. */
fun createDesktopWindow(databaseFile: File): WindowComponent {
  val applicationComponent = createDesktopGraph(databaseFile)
  // What `initializers` does first. The rest would set process-wide state that AppInitializersTest checks.
  applicationComponent.userComponentManager.create(UserSession.Anonymous(id = "test-session"))
  return ComponentHolder.component<WindowComponent.Factory>().create()
}

/** Builds the graph the same way and returns the games in it. */
fun createDesktopGameDefinitions(databaseFile: File): GameDefinitions =
  createDesktopGraph(databaseFile).gameDefinitions

fun createDesktopGameUis(databaseFile: File): Map<Game, GameUi> = createDesktopGraph(databaseFile).gameUis

/** Builds the graph with all its files next to [databaseFile], in the test's own directory. */
fun createDesktopGraph(
  databaseFile: File,
  imageCacheDirectory: File = databaseFile.resolveSibling("images"),
): DesktopApplicationComponent = createGraphFactory<DesktopApplicationComponent.Factory>().create(
  DesktopDatabaseFile(databaseFile),
  DesktopCatalogDirectory(databaseFile.absoluteFile.parentFile),
  DesktopUserDatabaseDirectory(databaseFile.absoluteFile.parentFile),
  ImageCacheDirectory(imageCacheDirectory.toOkioPath()),
)

/** Runs the app initializers the way `:app:desktop`'s `Main.kt` does. */
fun initializeDesktopApp(databaseFile: File, imageCacheDirectory: File): DesktopApplicationComponent =
  createDesktopGraph(databaseFile, imageCacheDirectory).also { it.initializers.initialize() }
