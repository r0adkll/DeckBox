package app.deckbox.features.settings.ui

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.DpSize
import app.deckbox.core.cards.CardTextMode
import app.deckbox.core.games.Game
import app.deckbox.features.settings.api.screen.SettingsScreen
import app.deckbox.features.settings.api.screen.SettingsScreen.Page
import app.deckbox.features.settings.test.FakeGameSettings
import assertk.assertThat
import assertk.assertions.containsOnly
import assertk.assertions.isEqualTo
import kotlin.test.Test

/** The real presenter, panes and UI together, for the two games of [testGameDefinitions]. */
@OptIn(ExperimentalTestApi::class)
class GamesPaneTest {

  private val gameSettings = FakeGameSettings()

  @Test
  fun theListSaysWhichLanguagesAreOn() = runComposeUiTest {
    setSettings(SettingsScreen())
    onNodeWithText("Light: English · Dark: English").assertIsDisplayed()

    gameSettings.setLanguageEnabled(Game.Pokemon, "ja", enabled = true)
    waitForIdle()

    onNodeWithText("Light: English, Japanese · Dark: English").assertIsDisplayed()
  }

  @Test
  fun eachGameHasASectionWithTheLanguagesItOffers() = runComposeUiTest {
    setSettings(SettingsScreen(Page.Games))

    onNodeWithText("Light").assert(isHeading())
    onNodeWithText("Dark").assert(isHeading())
    onAllNodes(isToggleable()).assertCountEquals(1)
  }

  @Test
  fun englishIsNotASwitch() = runComposeUiTest {
    setSettings(SettingsScreen(Page.Games))

    val rows = onAllNodesWithText("English cards")
    rows.assertCountEquals(2)
    rows.onFirst().assertHasNoClickAction().assertTextContains("Always on")
    rows.onFirst().assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.ToggleableState))
  }

  @Test
  fun japaneseIsASwitch() = runComposeUiTest {
    setSettings(SettingsScreen(Page.Games))
    val row = onNodeWithText("Japanese cards")
    row.assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Switch)).assertIsOff()

    row.performClick()
    row.assertIsOn()
    assertThat(gameSettings.enabledLanguages(Game.Pokemon)).containsOnly("en", "ja")

    row.performClick()
    row.assertIsOff()
    assertThat(gameSettings.enabledLanguages(Game.Pokemon)).containsOnly("en")
  }

  @Test
  fun theCardTextRowShowsOnceASecondLanguageIsOn() = runComposeUiTest {
    setSettings(SettingsScreen(Page.Games))
    onNodeWithText("Text on Japanese cards").assertDoesNotExist()

    onNodeWithText("Japanese cards").performClick()
    onNodeWithText("Text on Japanese cards").assertTextContains("English where available")

    onNodeWithText("Japanese cards").performClick()
    onNodeWithText("Text on Japanese cards").assertDoesNotExist()
  }

  @Test
  fun theCardTextIsChosenFromAMenu() = runComposeUiTest {
    gameSettings.setLanguageEnabled(Game.Pokemon, "ja", enabled = true)
    setSettings(SettingsScreen(Page.Games))

    onNodeWithText("Text on Japanese cards").performClick()
    onNodeWithText("As printed").performClick()
    waitForIdle()

    assertThat(gameSettings.cardTextMode).isEqualTo(CardTextMode.Printed)
    onNodeWithText("Text on Japanese cards").assertTextContains("As printed")
  }

  @Test
  fun thePaneSaysThatPricesAreNotConverted() = runComposeUiTest {
    setSettings(SettingsScreen(Page.Games))

    onNodeWithText("DeckBox does not convert currencies.", substring = true).performScrollTo().assertIsDisplayed()
  }

  @Test
  fun aWideWindowOpensOnThisPane() = runComposeUiTest {
    setSettings(SettingsScreen(), size = desktop)

    onNodeWithText("Light: English · Dark: English").assertIsSelected()
    onNodeWithText("Japanese cards").assertIsDisplayed()
  }

  private fun ComposeUiTest.setSettings(screen: SettingsScreen, size: DpSize = phone) =
    setRealSettings(screen, gameSettings = gameSettings, size = size)
}
