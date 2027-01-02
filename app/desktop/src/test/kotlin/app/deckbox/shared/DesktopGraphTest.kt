package app.deckbox.shared

import app.deckbox.common.screens.BaseScreen
import app.deckbox.common.screens.BoosterPackBuilderScreen
import app.deckbox.common.screens.BoosterPackPickerScreen
import app.deckbox.common.screens.BrowseScreen
import app.deckbox.common.screens.OverlayResultScreen
import app.deckbox.common.screens.RootScreen
import app.deckbox.common.screens.UrlScreen
import app.deckbox.core.cards.CardKey
import app.deckbox.core.cards.ExpansionKey
import app.deckbox.core.games.Game
import app.deckbox.expansions.screen.ExpansionDetailScreen
import app.deckbox.expansions.screen.ExpansionsScreen
import app.deckbox.features.boosterpacks.api.screen.BoosterPackScreen
import app.deckbox.features.cards.api.screen.CardDetailPagerScreen
import app.deckbox.features.cards.api.screen.CardDetailScreen
import app.deckbox.features.cards.api.screen.FavoritesScreen
import app.deckbox.features.collection.api.screen.CardCollectionEditorScreen
import app.deckbox.features.decks.api.screen.DeckBuilderScreen
import app.deckbox.features.decks.api.screen.DeckPickerScreen
import app.deckbox.features.decks.api.screen.DeckTextImporterScreen
import app.deckbox.features.decks.api.screen.DecksScreen
import app.deckbox.features.settings.api.screen.SettingsScreen
import app.deckbox.features.settings.ui.SettingsUiState
import app.deckbox.games.pokemon.impl.PokemonGameDefinition
import app.deckbox.games.pokemon.ui.PokemonGameUi
import app.deckbox.network.direct.DirectUsage
import app.deckbox.network.direct.ScrydexKeyState
import app.deckbox.network.direct.SecretStorageKind
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isInstanceOf
import assertk.assertions.isNotNull
import assertk.assertions.isSameInstanceAs
import assertk.assertions.isTrue
import com.slack.circuit.runtime.Navigator
import com.slack.circuit.runtime.screen.Screen
import com.slack.circuit.test.presenterTestOf
import java.io.File
import java.lang.reflect.Modifier
import java.nio.file.Files
import java.util.jar.JarFile
import java.util.prefs.Preferences
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlinx.coroutines.test.runTest

/**
 * Smoke test for the desktop object graph: every screen must resolve a presenter and a UI.
 *
 * Only `DesktopTestGraph.kt` touches the DI framework.
 */
class DesktopGraphTest {

  private val directory = Files.createTempDirectory("deckbox-graph-test").toFile()

  @AfterTest
  fun tearDown() {
    directory.deleteRecursively()
  }

  /**
   * Screens the graph must provide a presenter and a UI for.
   *
   * Creating a presenter that takes a multibound map throws a ClassCastException with Metro 1.6.1. See
   * `GameDefinitions`.
   */
  private val routedScreens: List<Screen> = listOf(
    DecksScreen(Game.Pokemon),
    DeckPickerScreen(Game.Pokemon),
    DeckBuilderScreen(id = "deck-id"),
    DeckTextImporterScreen(Game.Pokemon),
    BoosterPackScreen(Game.Pokemon),
    BoosterPackBuilderScreen(id = "pack-id"),
    BoosterPackPickerScreen(Game.Pokemon),
    BrowseScreen(Game.Pokemon),
    ExpansionsScreen(Game.Pokemon),
    ExpansionDetailScreen(ExpansionKey.of(Game.Pokemon, "en", "sv3")),
    CardCollectionEditorScreen(cardKey),
    cardDetailScreen,
    CardDetailPagerScreen(CardDetailPagerScreen.PagedCards.AsDeck(cardDetailScreen, deckId = "deck-id")),
    FavoritesScreen(Game.Pokemon),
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
    val circuit = createDesktopCircuit(directory)

    val missing = routedScreens.flatMap { screen ->
      listOfNotNull(
        "${screen.name}: no presenter".takeIf { circuit.presenter(screen, Navigator.NoOp) == null },
        "${screen.name}: no UI".takeIf { circuit.ui(screen) == null },
      )
    }

    assertThat(missing, "missing Circuit bindings").isEmpty()
  }

  @Test
  fun theRootContentResolves() {
    assertThat(createDesktopWindow(directory).deckBoxContent).isNotNull()
  }

  @Test
  fun unroutedScreensResolveNothing() {
    val circuit = createDesktopCircuit(directory)

    val resolved = unroutedScreens.filter { screen ->
      circuit.presenter(screen, Navigator.NoOp) != null || circuit.ui(screen) != null
    }

    assertThat(resolved.map { it.name }, "screens to move to routedScreens").isEmpty()
  }

  /**
   * Fails when a screen is added to any module but not to one of the lists above.
   *
   * [Screen] and [BaseScreen] are not sealed, so this compares against DeckBox's compiled classes on the classpath.
   */
  @Test
  fun everyDeclaredScreenIsListed() {
    val listed = (routedScreens + unroutedScreens).map { it.name }

    assertThat(listed.sorted()).isEqualTo(declaredScreenNames().sorted())
  }

  @Test
  fun theGraphOpensTheUserDatabaseInTheDirectoryItIsGiven() {
    val circuit = createDesktopCircuit(directory)

    routedScreens.forEach { circuit.presenter(it, Navigator.NoOp) }

    // `test-session` is the session of `createDesktopWindow`
    assertThat(File(directory, "user-test-session.db").isFile).isTrue()
  }

  @Test
  fun everySupportedGameHasADefinition() {
    val definitions = createDesktopGameDefinitions(directory)

    assertThat(definitions.all).containsExactly(PokemonGameDefinition)
    assertThat(definitions[Game.Pokemon]).isEqualTo(PokemonGameDefinition)
  }

  @Test
  fun everySupportedGameHasAUi() {
    val gameUis = createDesktopGameUis(directory)

    assertThat(gameUis).isEqualTo(mapOf(Game.Pokemon to PokemonGameUi))
    assertThat(gameUis.keys).isEqualTo(createDesktopGameDefinitions(directory).all.map { it.game }.toSet())
  }

  @Test
  fun aScrydexKeyCanBeKept() {
    val graph = createDesktopGraph(directory)

    assertThat(graph.scrydexCredentialStore.acceptsKeys).isTrue()
    assertThat(graph.scrydexCredentialStore).isSameInstanceAs(graph.scrydexCredentialStore)
    assertThat(graph.scrydexCredentialStore.observe().value).isEqualTo(ScrydexKeyState.NoKey)
  }

  @Test
  fun theDailyCreditLimitIsKept() {
    val usage = createDesktopGraph(directory).directModeUsage
    assertThat(usage.observe().value).isEqualTo(DirectUsage(spentToday = 0, limit = 150))
    try {
      for (limit in listOf(40, null)) {
        usage.dailyCreditLimit = limit

        assertThat(createDesktopGraph(directory).directModeUsage.dailyCreditLimit).isEqualTo(limit)
      }
    } finally {
      // The preferences are those of every test in this JVM
      usage.reset()
    }
  }

  /** Two would each have their own count of the same credits. */
  @Test
  fun thereIsOneCountOfTheCreditsSpent() {
    val graph = createDesktopGraph(directory)

    assertThat(graph.directModeUsage).isSameInstanceAs(graph.directModeUsage)
  }

  @Test
  fun theScrydexPaneIsListed() = runTest {
    val circuit = createDesktopCircuit(directory)
    val presenter = checkNotNull(circuit.presenter(SettingsScreen(), Navigator.NoOp))

    presenterTestOf({ presenter.present() as SettingsUiState }) {
      assertThat(awaitItem().panes.map { it.page })
        .containsExactly(SettingsScreen.Page.Games, SettingsScreen.Page.Appearance, SettingsScreen.Page.Scrydex)
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun secretsAreKeptForThisRunOnly() {
    val graph = createDesktopGraph(directory)

    assertThat(graph.secretStore.kind).isEqualTo(SecretStorageKind.ThisRunOnly)
    assertThat(graph.secretStore).isSameInstanceAs(graph.secretStore)
  }

  @Test
  fun preferencesAreInMemory() {
    assertThat(Preferences.userRoot()).isInstanceOf<InMemoryPreferences>()
  }

  private fun declaredScreenNames(): List<String> =
    System.getProperty("java.class.path").split(File.pathSeparator)
      .map(::File)
      .filter { it.exists() }
      .flatMap(::classNamesIn)
      .filter { it.startsWith("app.deckbox.") }
      .distinct()
      .map { Class.forName(it, false, BaseScreen::class.java.classLoader) }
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

private val cardKey = CardKey.of(Game.Pokemon, "en", "sv3-125")
private val cardDetailScreen = CardDetailScreen(cardKey, cardName = "Charizard ex")
