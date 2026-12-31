package app.deckbox.features.settings.api

import app.deckbox.core.settings.EnumSetting
import app.deckbox.core.settings.EnumSettingProvider

enum class ThemeMode(override val storageKey: String) : EnumSetting {
  System("system"),
  Light("light"),
  Dark("dark"),
  ;

  companion object : EnumSettingProvider<ThemeMode> {
    override fun fromStorageKey(key: String?): ThemeMode {
      return entries.find { it.storageKey == key } ?: System
    }
  }
}
