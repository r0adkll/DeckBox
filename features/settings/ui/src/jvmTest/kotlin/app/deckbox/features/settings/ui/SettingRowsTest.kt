package app.deckbox.features.settings.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.v2.runComposeUiTest
import app.deckbox.common.compose.theme.DeckBoxTheme
import app.deckbox.features.settings.api.ThemeMode
import app.deckbox.features.settings.test.FakeThemeSettings
import app.deckbox.features.settings.ui.composables.Header
import app.deckbox.features.settings.ui.composables.SettingListItem
import app.deckbox.features.settings.ui.composables.SwitchSetting
import app.deckbox.features.settings.ui.composables.ThemeModeSetting
import assertk.assertThat
import assertk.assertions.isEqualTo
import kotlin.test.Test

@OptIn(ExperimentalTestApi::class)
class SettingRowsTest {

  @Test
  fun aSwitchRowIsOneNodeThatTogglesOnClickAndOnSpace() = runComposeUiTest {
    var value by mutableStateOf(false)
    setContent {
      DeckBoxTheme {
        SwitchSetting(
          value = value,
          onValueChange = { value = it },
          headlineContent = { Text("Japanese cards") },
          supportingContent = { Text("Adds Japanese expansions") },
        )
      }
    }

    onAllNodes(isToggleable()).assertCountEquals(1)
    onAllNodes(hasClickAction()).assertCountEquals(1)
    val row = onNodeWithText("Japanese cards")
    row.assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Switch)).assertIsOff()

    row.performClick()
    row.assertIsOn()

    row.requestFocus()
    row.performKeyInput { pressKey(Key.Spacebar) }
    row.assertIsOff()
  }

  @Test
  fun aHeaderIsAHeadingAndAFixedSettingIsAPlainRow() = runComposeUiTest {
    setContent {
      DeckBoxTheme {
        Column {
          Header("Pokémon")
          SettingListItem(
            headlineContent = { Text("English cards") },
            supportingContent = { Text("Always on") },
          )
        }
      }
    }

    onNodeWithText("Pokémon").assert(isHeading())
    onNodeWithText("English cards").assertHasNoClickAction()
    onAllNodes(isToggleable()).assertCountEquals(0)
  }

  @Test
  fun theThemeIsChosenFromAMenu() = runComposeUiTest {
    val settings = FakeThemeSettings()
    var themeMode by mutableStateOf(settings.themeMode)
    setContent {
      DeckBoxTheme {
        ThemeModeSetting(
          themeMode = themeMode,
          onThemeModeChange = {
            settings.themeMode = it
            themeMode = it
          },
        )
      }
    }

    onAllNodes(hasClickAction()).assertCountEquals(1)
    onNodeWithText("Theme").performClick()
    onNodeWithText("Dark").performClick()

    assertThat(settings.themeMode).isEqualTo(ThemeMode.Dark)
  }
}
