package app.deckbox.features.settings.impl

import app.deckbox.core.di.AppScope
import app.deckbox.features.settings.api.ThemeMode
import app.deckbox.features.settings.api.ThemeSettings
import com.russhwolf.settings.ObservableSettings
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.ForScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import dev.zacsweers.metro.binding
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow

@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class, binding = binding<ThemeSettings>())
@Inject
class ThemeSettingsImpl(
  @ForScope(AppScope::class) override val settings: ObservableSettings,
  @ForScope(AppScope::class) override val scope: CoroutineScope,
) : ThemeSettings, AppSettings() {

  private val themeModeProperty = enumSetting(KEY_THEME, ThemeMode)
  override var themeMode: ThemeMode by themeModeProperty
  override fun observeThemeMode(): StateFlow<ThemeMode> = themeModeProperty.observe()

  private val useDynamicColorsProperty = booleanSetting(KEY_USE_DYNAMIC_COLORS, false)
  override var useDynamicColors: Boolean by useDynamicColorsProperty
  override fun observeUseDynamicColors(): StateFlow<Boolean> = useDynamicColorsProperty.observe()

  // By name: this is the app-wide store, which also holds the session id and must never be cleared
  override fun reset() = ThemeKeys.forEach(settings::remove)
}

internal const val KEY_THEME = "pref_theme"
internal const val KEY_USE_DYNAMIC_COLORS = "pref_dynamic_colors"

internal val ThemeKeys = listOf(KEY_THEME, KEY_USE_DYNAMIC_COLORS)
