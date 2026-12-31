package app.deckbox.common.compose.theme

import androidx.activity.compose.LocalActivity
import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

/** The window's own theme follows the system, so its bar icons have to be told when the app's theme differs. */
@Composable
actual fun ApplyStatusBar(useDarkColors: Boolean, colorScheme: ColorScheme) {
  val window = LocalActivity.current?.window ?: return
  val view = LocalView.current
  SideEffect {
    with(WindowCompat.getInsetsController(window, view)) {
      isAppearanceLightStatusBars = !useDarkColors
      isAppearanceLightNavigationBars = !useDarkColors
    }
  }
}
