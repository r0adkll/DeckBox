package app.deckbox

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyShortcut
import androidx.compose.ui.window.FrameWindowScope
import androidx.compose.ui.window.MenuBar
import deckbox.app.desktop.generated.resources.Res
import deckbox.app.desktop.generated.resources.menu_file
import deckbox.app.desktop.generated.resources.menu_preferences
import java.awt.Desktop
import org.jetbrains.compose.resources.stringResource

/**
 * Opens settings from the application menu. macOS has its own item for that, with its own name and shortcut. Other
 * systems get a menu bar with Ctrl+comma.
 */
@Composable
internal fun FrameWindowScope.PreferencesMenu(onOpenPreferences: () -> Unit) {
  val desktop = remember {
    if (Desktop.isDesktopSupported()) {
      Desktop.getDesktop().takeIf { it.isSupported(Desktop.Action.APP_PREFERENCES) }
    } else {
      null
    }
  }

  if (desktop != null) {
    val currentOnOpenPreferences by rememberUpdatedState(onOpenPreferences)
    DisposableEffect(desktop) {
      desktop.setPreferencesHandler { currentOnOpenPreferences() }
      onDispose { desktop.setPreferencesHandler(null) }
    }
  } else {
    MenuBar {
      Menu(stringResource(Res.string.menu_file)) {
        Item(
          stringResource(Res.string.menu_preferences),
          shortcut = KeyShortcut(Key.Comma, ctrl = true),
          onClick = onOpenPreferences,
        )
      }
    }
  }
}
