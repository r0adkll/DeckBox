package app.deckbox.features.settings.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Settings
import app.deckbox.core.app.ApplicationInfo
import app.deckbox.core.app.Flavor
import app.deckbox.features.settings.api.DataSource
import app.deckbox.features.settings.api.SettingsCapabilities
import app.deckbox.features.settings.api.screen.SettingsScreen.Page
import deckbox.features.settings.ui.generated.resources.Res
import deckbox.features.settings.ui.generated.resources.setting_theme_dark
import deckbox.features.settings.ui.generated.resources.setting_theme_light

/** Stand-ins that do not depend on which panes the app has, titled "Light" and "Dark" after two strings that the module has. */
internal val LightPane = SettingsPane(Page.Games, Res.string.setting_theme_light, Icons.Rounded.Settings)
internal val DarkPane = SettingsPane(Page.Scrydex, Res.string.setting_theme_dark, Icons.Rounded.Settings)

/** [DarkPane] follows design 0005's rule for the Scrydex connection pane. */
internal val testPanes = SettingsPanes(
  listOf(
    SettingsPanes.Entry(LightPane),
    SettingsPanes.Entry(DarkPane) { it.keyEntry && it.dataSource == DataSource.Direct },
  ),
)

internal val testApplicationInfo = ApplicationInfo(
  packageName = "app.deckbox",
  debugBuild = false,
  flavor = Flavor.Standard,
  versionName = "1.2.3",
  versionCode = 45,
)

/** A build where the user enters a Scrydex key. */
internal val ScrydexCapabilities = SettingsCapabilities(
  dynamicColor = false,
  dataSource = DataSource.Direct,
  keyEntry = true,
  shareExport = false,
)
