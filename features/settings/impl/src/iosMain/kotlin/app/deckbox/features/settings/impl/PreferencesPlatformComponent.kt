package app.deckbox.features.settings.impl

import app.deckbox.core.di.AppScope
import com.russhwolf.settings.NSUserDefaultsSettings
import com.russhwolf.settings.ObservableSettings
import dev.zacsweers.metro.ForScope
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn
import platform.Foundation.NSUserDefaults

actual interface PreferencesPlatformComponent {

  @SingleIn(AppScope::class)
  @Provides
  @ForScope(AppScope::class)
  fun provideSettings(delegate: NSUserDefaults): ObservableSettings = NSUserDefaultsSettings(delegate)

  @Provides
  fun provideSettingsFlusher(delegate: NSUserDefaults): SettingsFlusher = SettingsFlusher {
    check(delegate.synchronize()) { "Unable to save the settings" }
  }
}
