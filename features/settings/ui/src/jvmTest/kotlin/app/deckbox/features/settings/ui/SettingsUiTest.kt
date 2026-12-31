package app.deckbox.features.settings.ui

import androidx.compose.foundation.layout.requiredSize
import androidx.compose.material3.Text
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.WindowSizeClass
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import app.deckbox.common.compose.LocalWindowSizeClass
import app.deckbox.common.compose.theme.DeckBoxTheme
import app.deckbox.features.settings.api.ThemeMode
import app.deckbox.features.settings.api.screen.SettingsScreen
import app.deckbox.features.settings.api.screen.SettingsScreen.Page
import app.deckbox.features.settings.ui.composables.ActionSetting
import app.deckbox.features.settings.ui.composables.SettingPaneLayout
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import kotlin.test.Test

@OptIn(ExperimentalTestApi::class)
class SettingsUiTest {

  private val phone = DpSize(400.dp, 800.dp)
  private val desktop = DpSize(1000.dp, 700.dp)

  private var windowSize by mutableStateOf(phone)
  private val events = mutableListOf<SettingsUiEvent>()

  @Test
  fun onePaneRootShowsTheListAndTheVersion() = runComposeUiTest {
    setSettings(SettingsScreen())

    onNodeWithText("Settings").assertIsDisplayed()
    onNodeWithText("Light").assertIsDisplayed()
    onNodeWithText("Dark").assertIsDisplayed()
    onNodeWithText("DeckBox 1.2.3 (45)").assertIsDisplayed()
    onNodeWithText("Content of Games").assertDoesNotExist()
    assertThat(events).containsExactly(SettingsUiEvent.PageShown(Page.Root))
  }

  @Test
  fun onePaneOpensAClickedPane() = runComposeUiTest {
    setSettings(SettingsScreen())
    events.clear()

    onNodeWithText("Dark").performClick()

    assertThat(events).containsExactly(SettingsUiEvent.PaneClick(DarkPane))
  }

  @Test
  fun onePaneShowsAPageAloneWithABackButton() = runComposeUiTest {
    setSettings(SettingsScreen(Page.Scrydex))
    events.clear()

    onNodeWithText("Content of Scrydex").assertIsDisplayed()
    onNodeWithText("Light").assertDoesNotExist()
    onNodeWithContentDescription("Back").performClick()

    assertThat(events).containsExactly(SettingsUiEvent.Back)
  }

  @Test
  fun aPageTheBuildDoesNotHaveShowsTheList() = runComposeUiTest {
    setSettings(SettingsScreen(Page.About))

    onNodeWithText("Light").assertIsDisplayed()
    onNodeWithText("Dark").assertIsDisplayed()
  }

  @Test
  fun twoPaneShowsThePaneForTheScreensPage() = runComposeUiTest {
    windowSize = desktop
    setSettings(SettingsScreen(Page.Scrydex))

    onNodeWithText("Content of Scrydex").assertIsDisplayed()
    onNodeWithText("Dark").assertIsSelected()
    onNodeWithText("Light").assertIsNotSelected()
  }

  @Test
  fun twoPaneSelectsTheFirstPaneAndKeepsTheSelectionLocal() = runComposeUiTest {
    windowSize = desktop
    setSettings(SettingsScreen())
    onNodeWithText("Content of Games").assertIsDisplayed()

    onNodeWithText("Dark").performClick()
    waitForIdle()

    onNodeWithText("Content of Scrydex").assertIsDisplayed()
    onNodeWithText("Content of Games").assertDoesNotExist()
    assertThat(events)
      .containsExactly(SettingsUiEvent.PageShown(Page.Games), SettingsUiEvent.PageShown(Page.Scrydex))
  }

  @Test
  fun twoPaneBackButtonLeavesSettings() = runComposeUiTest {
    windowSize = desktop
    setSettings(SettingsScreen(Page.Scrydex))
    events.clear()

    onNodeWithContentDescription("Back").performClick()

    assertThat(events).containsExactly(SettingsUiEvent.Close)
  }

  @Test
  fun narrowingDropsTheSelectionAndShowsTheList() = runComposeUiTest {
    windowSize = desktop
    setSettings(SettingsScreen())
    onNodeWithText("Dark").performClick()

    windowSize = phone
    waitForIdle()
    onNodeWithText("Light").assertIsDisplayed()
    onNodeWithText("Content of Scrydex").assertDoesNotExist()

    windowSize = desktop
    waitForIdle()
    onNodeWithText("Light").assertIsSelected()
  }

  @Test
  fun narrowingShowsThePageTheScreenWasOpenedWith() = runComposeUiTest {
    windowSize = desktop
    setSettings(SettingsScreen(Page.Scrydex))
    onNodeWithText("Light").performClick()

    windowSize = phone
    waitForIdle()

    onNodeWithText("Content of Scrydex").assertIsDisplayed()
    onNodeWithText("Light").assertDoesNotExist()
  }

  @Test
  fun anExpandedWindowWithoutPanesShowsTheListAlone() = runComposeUiTest {
    windowSize = desktop
    setSettings(SettingsScreen(), panes = emptyList())
    events.clear()

    onNodeWithText("DeckBox 1.2.3 (45)").assertIsDisplayed()
    onNodeWithContentDescription("Back").performClick()

    assertThat(events).containsExactly(SettingsUiEvent.Back)
  }

  @Test
  fun tabMovesThroughTheListThenThePane() = runComposeUiTest {
    windowSize = desktop
    setSettings(SettingsScreen())

    pressTab()
    onNodeWithContentDescription("Back").assertIsFocused()
    pressTab()
    onNodeWithText("Light").assertIsFocused()
    pressTab()
    onNodeWithText("Dark").assertIsFocused()
    pressTab()
    onNodeWithText("Content of Games").assertIsFocused()
  }

  @Test
  fun twoPanesNeedRoomForBoth() = runComposeUiTest {
    // An expanded window with a detail screen open beside settings
    windowSize = desktop
    setSettings(SettingsScreen(), modifier = Modifier.requiredSize(460.dp, 700.dp))

    onNodeWithText("Light").assertIsDisplayed()
    onNodeWithText("Content of Games").assertDoesNotExist()
  }

  private fun ComposeUiTest.pressTab() = onRoot().performKeyInput { pressKey(Key.Tab) }

  @OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
  private fun ComposeUiTest.setSettings(
    screen: SettingsScreen,
    panes: List<SettingsPane> = listOf(LightPane, DarkPane),
    modifier: Modifier = Modifier,
  ) {
    assertThat(events).isEmpty()
    setContent {
      CompositionLocalProvider(LocalWindowSizeClass provides WindowSizeClass.calculateFromSize(windowSize)) {
        DeckBoxTheme {
          SettingsLayout(
            screen = screen,
            state = SettingsUiState(
              panes = panes,
              applicationInfo = testApplicationInfo,
              appearance = AppearanceSettingsInfo(ThemeMode.System, useDynamicColors = null),
              eventSink = events::add,
            ),
            paneContent = { pane, onBackClick ->
              SettingPaneLayout(title = "Pane", onBackClick = onBackClick) {
                ActionSetting(headlineContent = { Text("Content of ${pane.page}") }, onClick = {})
              }
            },
            modifier = Modifier.requiredSize(windowSize).then(modifier),
          )
        }
      }
    }
  }
}
