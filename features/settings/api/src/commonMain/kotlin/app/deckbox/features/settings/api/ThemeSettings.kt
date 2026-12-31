package app.deckbox.features.settings.api

import kotlinx.coroutines.flow.StateFlow

/** How the app looks on this device. App-wide, because it is read before a user session exists. */
interface ThemeSettings {

  var themeMode: ThemeMode
  fun observeThemeMode(): StateFlow<ThemeMode>

  /** Whether the theme follows the system's wallpaper colours. Only Android supports it. */
  var useDynamicColors: Boolean
  fun observeUseDynamicColors(): StateFlow<Boolean>

  /** Removes the stored values, so that every observer receives the defaults. */
  fun reset()
}
