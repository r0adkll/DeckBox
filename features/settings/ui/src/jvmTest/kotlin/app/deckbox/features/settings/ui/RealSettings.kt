package app.deckbox.features.settings.ui

import androidx.compose.foundation.layout.requiredSize
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.WindowSizeClass
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import app.deckbox.common.compose.LocalWindowSizeClass
import app.deckbox.common.compose.theme.DeckBoxTheme
import app.deckbox.features.settings.api.DataSource
import app.deckbox.features.settings.api.GameSettings
import app.deckbox.features.settings.api.SettingsCapabilities
import app.deckbox.features.settings.api.ThemeSettings
import app.deckbox.features.settings.api.screen.SettingsScreen
import app.deckbox.features.settings.test.FakeGameSettings
import app.deckbox.features.settings.test.FakeThemeSettings
import app.deckbox.games.api.ui.LocalGameUis
import app.deckbox.network.direct.DirectModeUsage
import app.deckbox.network.direct.ScrydexCredentialStore
import app.deckbox.network.test.FakeDirectModeUsage
import app.deckbox.network.test.FakeScrydexCredentialStore
import com.slack.circuit.runtime.Navigator
import com.slack.circuit.test.FakeNavigator

internal val phone = DpSize(400.dp, 800.dp)
internal val desktop = DpSize(1000.dp, 700.dp)

/** Shows the real presenter, panes and UI together. */
@OptIn(ExperimentalTestApi::class, ExperimentalMaterial3WindowSizeClassApi::class)
internal fun ComposeUiTest.setRealSettings(
  screen: SettingsScreen,
  themeSettings: ThemeSettings = FakeThemeSettings(),
  gameSettings: GameSettings = FakeGameSettings(),
  dynamicColor: Boolean = false,
  size: DpSize = phone,
  keyEntry: Boolean = false,
  credentialStore: ScrydexCredentialStore = FakeScrydexCredentialStore(),
  directModeUsage: DirectModeUsage = FakeDirectModeUsage(),
  navigator: Navigator = FakeNavigator(screen),
) {
  val presenter = SettingsPresenter(
    screen = screen,
    navigator = navigator,
    capabilities = SettingsCapabilities(
      dynamicColor = dynamicColor,
      dataSource = DataSource.Direct,
      keyEntry = keyEntry,
      shareExport = false,
    ),
    applicationInfo = testApplicationInfo,
    settingsPanes = SettingsPanes(),
    themeSettings = themeSettings,
    gameSettings = gameSettings,
    scrydexCredentialStore = credentialStore,
    directModeUsage = directModeUsage,
    gameDefinitions = testGameDefinitions,
  )
  setContent {
    CompositionLocalProvider(
      LocalWindowSizeClass provides WindowSizeClass.calculateFromSize(size),
      LocalGameUis provides testGameUis,
    ) {
      DeckBoxTheme {
        SettingsUi(screen, presenter.present(), Modifier.requiredSize(size))
      }
    }
  }
}
