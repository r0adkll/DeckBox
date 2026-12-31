package app.deckbox.shared.root

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.exclude
import androidx.compose.foundation.layout.statusBars
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import app.deckbox.common.compose.LocalWindowSizeClass
import app.deckbox.common.compose.currentWindowSizeClass
import app.deckbox.common.compose.deckBoxSystemBars
import app.deckbox.common.compose.extensions.shouldUseDarkColors
import app.deckbox.common.compose.extensions.shouldUseDynamicColors
import app.deckbox.common.compose.theme.DeckBoxTheme
import app.deckbox.core.games.Game
import app.deckbox.features.settings.api.ThemeSettings
import app.deckbox.games.api.ui.GameUi
import app.deckbox.games.api.ui.LocalGameUis
import app.deckbox.shared.navigator.OpenUrlNavigator
import com.slack.circuit.backstack.SaveableBackStack
import com.slack.circuit.foundation.Circuit
import com.slack.circuit.foundation.CircuitCompositionLocals
import com.slack.circuit.runtime.Navigator
import dev.zacsweers.metro.Inject

/** The app's root content, drawn inside the given window insets (desktop windows). */
@Inject
class DeckBoxContentWithInsets(
  private val circuit: Circuit,
  private val themeSettings: ThemeSettings,
  private val gameUis: Map<Game, GameUi>,
) {
  @Composable
  operator fun invoke(
    backstack: SaveableBackStack,
    navigator: Navigator,
    onOpenUrl: (String) -> Unit,
    windowInsets: WindowInsets,
    modifier: Modifier = Modifier,
  ) = DeckBoxRoot(
    backstack = backstack,
    navigator = navigator,
    circuit = circuit,
    themeSettings = themeSettings,
    gameUis = gameUis,
    onOpenUrl = onOpenUrl,
    windowInsets = windowInsets,
    modifier = modifier,
  )
}

/** The app's root content, inset by the system bars (Android and iOS). */
@Inject
class DeckBoxContent(
  private val circuit: Circuit,
  private val themeSettings: ThemeSettings,
  private val gameUis: Map<Game, GameUi>,
) {
  @Composable
  operator fun invoke(
    backstack: SaveableBackStack,
    navigator: Navigator,
    onOpenUrl: (String) -> Unit,
    modifier: Modifier = Modifier,
  ) = DeckBoxRoot(
    backstack = backstack,
    navigator = navigator,
    circuit = circuit,
    themeSettings = themeSettings,
    gameUis = gameUis,
    onOpenUrl = onOpenUrl,
    windowInsets = WindowInsets.deckBoxSystemBars.exclude(WindowInsets.statusBars),
    modifier = modifier,
  )
}

@Composable
private fun DeckBoxRoot(
  backstack: SaveableBackStack,
  navigator: Navigator,
  onOpenUrl: (String) -> Unit,
  windowInsets: WindowInsets,
  circuit: Circuit,
  themeSettings: ThemeSettings,
  gameUis: Map<Game, GameUi>,
  modifier: Modifier = Modifier,
) {
  val urlNavigator: Navigator = remember(navigator) {
    OpenUrlNavigator(navigator, onOpenUrl)
  }

  CompositionLocalProvider(
    LocalWindowSizeClass provides currentWindowSizeClass(),
    LocalGameUis provides gameUis,
  ) {
    CircuitCompositionLocals(circuit) {
      DeckBoxTheme(
        useDarkColors = themeSettings.shouldUseDarkColors(),
        useDynamicColors = themeSettings.shouldUseDynamicColors(),
      ) {
        Home(
          backstack = backstack,
          navigator = urlNavigator,
          windowInsets = windowInsets,
          modifier = modifier,
        )
      }
    }
  }
}
