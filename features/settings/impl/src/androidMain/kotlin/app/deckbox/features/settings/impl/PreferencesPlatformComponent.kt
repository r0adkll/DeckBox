package app.deckbox.features.settings.impl

import android.annotation.SuppressLint
import android.app.Application
import android.content.SharedPreferences
import androidx.preference.PreferenceManager
import app.deckbox.core.di.AppScope
import com.russhwolf.settings.ObservableSettings
import com.russhwolf.settings.SharedPreferencesSettings
import dev.zacsweers.metro.ForScope
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn

actual interface PreferencesPlatformComponent {

  @SingleIn(AppScope::class)
  @Provides
  @ForScope(AppScope::class)
  fun provideSettings(delegate: AppSharedPreferences): ObservableSettings {
    return SharedPreferencesSettings(delegate)
  }

  /** A `commit` also writes what earlier `apply` calls have not yet saved, so it needs no changes of its own. */
  @SuppressLint("ApplySharedPref")
  @Provides
  fun provideSettingsFlusher(delegate: AppSharedPreferences): SettingsFlusher = SettingsFlusher {
    check(delegate.edit().commit()) { "Unable to save the settings" }
  }

  @SingleIn(AppScope::class)
  @Provides
  fun provideAppPreferences(
    context: Application,
  ): AppSharedPreferences = PreferenceManager.getDefaultSharedPreferences(context)
}

typealias AppSharedPreferences = SharedPreferences
