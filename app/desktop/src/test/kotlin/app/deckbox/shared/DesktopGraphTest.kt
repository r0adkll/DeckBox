package app.deckbox.shared

import app.deckbox.common.screens.BoosterPackBuilderScreen
import app.deckbox.common.screens.BoosterPackPickerScreen
import app.deckbox.common.screens.BoosterPackScreen
import app.deckbox.common.screens.BrowseScreen
import app.deckbox.common.screens.CardCollectionEditorScreen
import app.deckbox.common.screens.CardDetailPagerScreen
import app.deckbox.common.screens.CardDetailScreen
import app.deckbox.common.screens.DeckBoxScreen
import app.deckbox.common.screens.DeckBuilderScreen
import app.deckbox.common.screens.DeckPickerScreen
import app.deckbox.common.screens.DeckTextImporterScreen
import app.deckbox.common.screens.DecksScreen
import app.deckbox.common.screens.ExpansionDetailScreen
import app.deckbox.common.screens.ExpansionsScreen
import app.deckbox.common.screens.OverlayResultScreen
import app.deckbox.common.screens.RootScreen
import app.deckbox.common.screens.SettingsScreen
import app.deckbox.common.screens.UrlScreen
import app.deckbox.core.games.Game
import app.deckbox.games.pokemon.impl.PokemonGameDefinition
import assertk.assertThat
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isInstanceOf
import assertk.assertions.isTrue
import com.slack.circuit.runtime.Navigator
import com.slack.circuit.runtime.screen.Screen
import java.io.File
import java.lang.reflect.Modifier
import java.nio.file.Files
import java.util.jar.JarFile
import java.util.prefs.Preferences
import kotlin.test.AfterTest
import kotlin.test.Test

/**
 * Smoke test for the desktop object graph: every screen must resolve a presenter and a UI.
 *
 * Only `DesktopTestGraph.kt` touches the DI framework.
 */
class DesktopGraphTest {

  private val directory = Files.createTempDirectory("deckbox-graph-test").toFile()
  private val databaseFile = File(directory, "deckbox.db")

  @AfterTest
  fun tearDown() {
    directory.deleteRecursively()
  }

  /** Screens the graph must provide a presenter and a UI for. */
  private val routedScreens: List<Screen> = listOf(
    DecksScreen(),
    DeckPickerScreen(),
    DeckBuilderScreen(id = "deck-id"),
    DeckTextImporterScreen(),
    BoosterPackScreen(),
    BoosterPackBuilderScreen(id = "pack-id"),
    BoosterPackPickerScreen(),
    BrowseScreen(),
    ExpansionsScreen(),
    ExpansionDetailScreen(expansionId = "sv3"),
    CardCollectionEditorScreen(cardId = "sv3-125", cardName = "Charizard ex", cardImageLarge = "large.png"),
    cardDetailScreen,
    CardDetailPagerScreen(CardDetailPagerScreen.PagedCards.AsDeck(cardDetailScreen, deckId = "deck-id")),
    SettingsScreen(),
  )

  /**
   * Screens that by design have neither: [RootScreen] is the empty detail pane, [UrlScreen] is intercepted by
   * `OpenUrlNavigator`, and [OverlayResultScreen] by `BottomSheetOverlay`.
   */
  private val unroutedScreens: List<Screen> = listOf(
    RootScreen(),
    UrlScreen(url = "https://example.com"),
    OverlayResultScreen<Unit>(),
  )

  @Test
  fun everyRoutedScreenResolvesAPresenterAndAUi() {
    val circuit = createDesktopCircuit(databaseFile)

    val missing = routedScreens.flatMap { screen ->
      listOfNotNull(
        "${screen.name}: no presenter".takeIf { circuit.presenter(screen, Navigator.NoOp) == null },
        "${screen.name}: no UI".takeIf { circuit.ui(screen) == null },
      )
    }

    assertThat(missing, "missing Circuit bindings").isEmpty()
  }

  @Test
  fun unroutedScreensResolveNothing() {
    val circuit = createDesktopCircuit(databaseFile)

    val resolved = unroutedScreens.filter { screen ->
      circuit.presenter(screen, Navigator.NoOp) != null || circuit.ui(screen) != null
    }

    assertThat(resolved.map { it.name }, "screens to move to routedScreens").isEmpty()
  }

  /**
   * Fails when a screen is added to `:common:screens` but not to one of the lists above.
   *
   * [Screen] and [DeckBoxScreen] are not sealed, so this compares against the compiled classes of that module.
   * It cannot see a screen declared in another module.
   */
  @Test
  fun everyDeclaredScreenIsListed() {
    val listed = (routedScreens + unroutedScreens).map { it.name }

    assertThat(listed.sorted()).isEqualTo(declaredScreenNames().sorted())
  }

  @Test
  fun theGraphOpensTheDatabaseItIsGiven() {
    val circuit = createDesktopCircuit(databaseFile)

    routedScreens.forEach { circuit.presenter(it, Navigator.NoOp) }

    assertThat(databaseFile.isFile).isTrue()
  }

  @Test
  fun everySupportedGameHasADefinition() {
    val definitions = createDesktopGameDefinitions(databaseFile)

    assertThat(definitions).isEqualTo(mapOf(Game.Pokemon to PokemonGameDefinition))
  }

  @Test
  fun preferencesAreInMemory() {
    assertThat(Preferences.userRoot()).isInstanceOf<InMemoryPreferences>()
  }

  private fun declaredScreenNames(): List<String> =
    classNamesIn(File(DeckBoxScreen::class.java.protectionDomain.codeSource.location.toURI()))
      .map { Class.forName(it, false, DeckBoxScreen::class.java.classLoader) }
      .filter { Screen::class.java.isAssignableFrom(it) && !Modifier.isAbstract(it.modifiers) }
      .map { it.simpleName }

  /** The classes in a jar or a class directory, whichever Gradle put on the classpath. */
  private fun classNamesIn(location: File): List<String> {
    val paths = if (location.isDirectory) {
      location.walk().filter { it.isFile }.map { it.relativeTo(location).invariantSeparatorsPath }.toList()
    } else {
      JarFile(location).use { jar -> jar.entries().asSequence().map { it.name }.toList() }
    }
    return paths
      .filter { it.endsWith(".class") && !it.startsWith("META-INF/") }
      .map { it.removeSuffix(".class").replace('/', '.') }
  }

  private val Screen.name: String get() = this::class.java.simpleName
}

private val cardDetailScreen = CardDetailScreen(cardId = "sv3-125", cardName = "Charizard ex")
