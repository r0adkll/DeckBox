package app.deckbox.common.compose.extensions

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import app.deckbox.features.settings.api.ThemeMode
import app.deckbox.features.settings.api.ThemeSettings

@Composable
fun ThemeSettings.shouldUseDarkColors(): Boolean {
  val themeMode by observeThemeMode().collectAsState()
  return when (themeMode) {
    ThemeMode.System -> isSystemInDarkTheme()
    ThemeMode.Light -> false
    ThemeMode.Dark -> true
  }
}

@Composable
fun ThemeSettings.shouldUseDynamicColors(): Boolean {
  return observeUseDynamicColors().collectAsState().value
}
