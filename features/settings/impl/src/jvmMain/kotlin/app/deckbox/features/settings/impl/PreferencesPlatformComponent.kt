package app.deckbox.features.settings.impl

import app.deckbox.core.di.AppScope
import com.russhwolf.settings.ObservableSettings
import com.russhwolf.settings.PreferencesSettings
import dev.zacsweers.metro.ForScope
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn
import java.util.prefs.Preferences

actual interface PreferencesPlatformComponent {

  @SingleIn(AppScope::class)
  @Provides
  @ForScope(AppScope::class)
  fun provideSettings(delegate: Preferences): ObservableSettings = PreferencesSettings(delegate)

  @Provides
  fun provideSettingsFlusher(delegate: Preferences): SettingsFlusher = SettingsFlusher { delegate.flush() }
}
