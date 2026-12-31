package app.deckbox.features.settings.ui

import androidx.compose.foundation.layout.requiredSize
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.WindowSizeClass
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import app.deckbox.common.compose.LocalWindowSizeClass
import app.deckbox.common.compose.theme.DeckBoxTheme
import app.deckbox.features.settings.api.DataSource
import app.deckbox.features.settings.api.SettingsCapabilities
import app.deckbox.features.settings.api.ThemeMode
import app.deckbox.features.settings.api.screen.SettingsScreen
import app.deckbox.features.settings.api.screen.SettingsScreen.Page
import app.deckbox.features.settings.test.FakeThemeSettings
import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isTrue
import com.slack.circuit.test.FakeNavigator
import kotlin.test.Test

/** The real presenter, panes and UI together. */
@OptIn(ExperimentalTestApi::class)
class AppearancePaneTest {

  private val phone = DpSize(400.dp, 800.dp)
  private val desktop = DpSize(1000.dp, 700.dp)
  private val themeSettings = FakeThemeSettings()

  @Test
  fun theListSaysWhichThemeIsSet() = runComposeUiTest {
    themeSettings.themeMode = ThemeMode.Dark
    setSettings(SettingsScreen())

    onNodeWithText("Appearance").assertIsDisplayed()
    onNodeWithText("Dark theme").assertIsDisplayed()
  }

  @Test
  fun choosingAThemeUpdatesTheRow() = runComposeUiTest {
    setSettings(SettingsScreen(Page.Appearance))

    onNodeWithText("Theme").performClick()
    onNodeWithText("Dark").performClick()
    waitForIdle()

    assertThat(themeSettings.themeMode).isEqualTo(ThemeMode.Dark)
    onNodeWithText("Dark").assertIsDisplayed()
    onNodeWithText("System").assertDoesNotExist()
  }

  @Test
  fun dynamicColorIsASwitchWhereItIsSupported() = runComposeUiTest {
    setSettings(SettingsScreen(Page.Appearance), dynamicColor = true)

    onNodeWithText("Dynamic color").assertIsOff().performClick()
    waitForIdle()

    onNodeWithText("Dynamic color").assertIsOn()
    assertThat(themeSettings.useDynamicColors).isTrue()
  }

  @Test
  fun dynamicColorIsAbsentWhereItIsNotSupported() = runComposeUiTest {
    setSettings(SettingsScreen(Page.Appearance), dynamicColor = false)

    onNodeWithText("Theme").assertIsDisplayed()
    onNodeWithText("Dynamic color").assertDoesNotExist()
  }

  @Test
  fun aWideWindowShowsThePaneBesideTheList() = runComposeUiTest {
    setSettings(SettingsScreen(), size = desktop)

    onNodeWithText("System theme").assertIsSelected()
    onNodeWithText("Theme").assertIsDisplayed()
  }

  @OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
  private fun ComposeUiTest.setSettings(
    screen: SettingsScreen,
    dynamicColor: Boolean = false,
    size: DpSize = phone,
  ) {
    val presenter = SettingsPresenter(
      screen = screen,
      navigator = FakeNavigator(screen),
      capabilities = SettingsCapabilities(
        dynamicColor = dynamicColor,
        dataSource = DataSource.Direct,
        keyEntry = false,
        shareExport = false,
      ),
      applicationInfo = testApplicationInfo,
      settingsPanes = SettingsPanes(),
      themeSettings = themeSettings,
    )
    setContent {
      CompositionLocalProvider(LocalWindowSizeClass provides WindowSizeClass.calculateFromSize(size)) {
        DeckBoxTheme {
          SettingsUi(screen, presenter.present(), Modifier.requiredSize(size))
        }
      }
    }
  }
}
