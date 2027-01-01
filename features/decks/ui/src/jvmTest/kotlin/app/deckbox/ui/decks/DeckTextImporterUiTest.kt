package app.deckbox.ui.decks

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.text.input.TextFieldValue
import app.deckbox.common.compose.theme.DeckBoxTheme
import app.deckbox.ui.decks.importer.DeckTextImporter
import app.deckbox.ui.decks.importer.DeckTextImporterUiState
import kotlin.test.Test

@OptIn(ExperimentalTestApi::class)
class DeckTextImporterUiTest {

  @Test
  fun theExampleStartsOnItsOwnLine() = runComposeUiTest {
    setContent { DeckBoxTheme { DeckTextImporter(state(text = "", isImportEnabled = false)) } }

    onNodeWithText("[SET NUMBER]\n\nFor example:\n\n1 Charmander", substring = true).assertExists()
    onAllNodesWithContentDescription("Import deck").assertCountEquals(0)
  }

  @Test
  fun aTextThatCanBeImportedHasTheButton() = runComposeUiTest {
    setContent { DeckBoxTheme { DeckTextImporter(state(text = "4 Charmander OBF 26", isImportEnabled = true)) } }

    onNodeWithContentDescription("Import deck").assertExists()
    onAllNodesWithText("For example", substring = true).assertCountEquals(0)
  }

  private fun state(text: String, isImportEnabled: Boolean) = DeckTextImporterUiState(
    textField = TextFieldValue(text),
    isLoading = false,
    isImportEnabled = isImportEnabled,
    eventSink = {},
  )
}
