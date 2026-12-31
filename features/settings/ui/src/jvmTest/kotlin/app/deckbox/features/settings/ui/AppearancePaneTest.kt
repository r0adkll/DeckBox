package app.deckbox.features.settings.ui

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
import app.deckbox.features.settings.api.ThemeMode
import app.deckbox.features.settings.api.screen.SettingsScreen
import app.deckbox.features.settings.api.screen.SettingsScreen.Page
import app.deckbox.features.settings.test.FakeThemeSettings
import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isTrue
import kotlin.test.Test

/** The real presenter, panes and UI together. */
@OptIn(ExperimentalTestApi::class)
class AppearancePaneTest {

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
    setSettings(SettingsScreen(Page.Appearance), size = desktop)

    onNodeWithText("System theme").assertIsSelected()
    onNodeWithText("Theme").assertIsDisplayed()
  }

  private fun ComposeUiTest.setSettings(
    screen: SettingsScreen,
    dynamicColor: Boolean = false,
    size: DpSize = phone,
  ) = setRealSettings(screen, themeSettings = themeSettings, dynamicColor = dynamicColor, size = size)
}
