package app.deckbox.features.settings.test

import app.deckbox.features.settings.api.ThemeMode
import app.deckbox.features.settings.api.ThemeSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** In-memory [ThemeSettings] with the same defaults as production. Writing a property emits on its flow. */
class FakeThemeSettings : ThemeSettings {

  private val themeModeFlow = MutableStateFlow(ThemeMode.System)
  override var themeMode: ThemeMode by themeModeFlow
  override fun observeThemeMode(): StateFlow<ThemeMode> = themeModeFlow

  private val useDynamicColorsFlow = MutableStateFlow(false)
  override var useDynamicColors: Boolean by useDynamicColorsFlow
  override fun observeUseDynamicColors(): StateFlow<Boolean> = useDynamicColorsFlow

  override fun reset() {
    themeMode = ThemeMode.System
    useDynamicColors = false
  }
}
