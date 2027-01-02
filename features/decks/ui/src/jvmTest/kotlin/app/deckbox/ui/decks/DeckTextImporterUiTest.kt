package app.deckbox.ui.decks

import androidx.compose.foundation.layout.requiredSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import app.deckbox.common.compose.theme.DeckBoxTheme
import app.deckbox.common.compose.widgets.CatalogNotice
import app.deckbox.common.compose.widgets.CatalogStatus
import app.deckbox.features.decks.api.import.LookUpCost
import app.deckbox.ui.decks.importer.DeckTextImporter
import app.deckbox.ui.decks.importer.DeckTextImporterUiState
import java.io.File
import javax.imageio.ImageIO
import kotlin.test.Test
import kotlinx.collections.immutable.persistentListOf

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

  @Test
  fun theImportAndTheRetryNameTheirCost() {
    val labels = mapOf(
      null to listOf("Import deck", "Retry"),
      LookUpCost(1) to listOf("Import deck · about 1 credit", "Retry · about 1 credit"),
      LookUpCost(2) to listOf("Import deck · about 2 credits", "Retry · about 2 credits"),
      LookUpCost(1, isMinimum = true) to
        listOf("Import deck · at least 1 credit", "Retry · at least 1 credit"),
      LookUpCost(2, isMinimum = true) to
        listOf("Import deck · at least 2 credits", "Retry · at least 2 credits"),
    )
    for ((cost, texts) in labels) {
      runComposeUiTest {
        val state = state("4 Charmander OBF 26", isImportEnabled = true)
          .copy(isLookUpFailed = true, lookUpCost = cost)
        setContent {
          DeckBoxTheme { DeckTextImporter(state, Modifier.requiredSize(400.dp, 800.dp).testTag(SCREEN)) }
        }

        onNodeWithContentDescription(texts[0]).assertIsDisplayed()
        onNodeWithText(texts[1]).assertIsDisplayed()
        val image = onNodeWithTag(SCREEN).captureToImage().toAwtImage()
        val name = "importer-cost-${cost?.credits}-${cost?.isMinimum}"
        val file = File("build/renders/$name.png").apply { parentFile.mkdirs() }
        ImageIO.write(image, "png", file)
      }
    }
  }

  @Test
  fun aFailedLookUpIsAnnouncedAboveTheText() {
    val messages = mapOf(
      CatalogStatus() to "Uh-oh! Unable to look up these cards",
      CatalogStatus(CatalogNotice.NotInBuild) to "The card catalog is not available in this build.",
      CatalogStatus(CatalogNotice.NoKey) to "Connect Scrydex to browse cards.",
      CatalogStatus(CatalogNotice.LimitReached) to "Today's credit limit is reached.",
    )
    for ((catalog, message) in messages) {
      runComposeUiTest {
        val state = state("4 Charmander OBF 26", isImportEnabled = false).copy(isLookUpFailed = true, catalog = catalog)
        setContent {
          DeckBoxTheme { DeckTextImporter(state, Modifier.requiredSize(400.dp, 800.dp).testTag(SCREEN)) }
        }

        onNodeWithText(message).assertIsDisplayed()
          .assert(SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite))
        onNodeWithText("4 Charmander OBF 26").assertIsDisplayed()
        onNodeWithText("Retry").run { if (catalog.blocked == null) assertIsDisplayed() else assertDoesNotExist() }
        val image = onNodeWithTag(SCREEN).captureToImage().toAwtImage()
        val file = File("build/renders/importer-${catalog.blocked ?: "failed"}.png").apply { parentFile.mkdirs() }
        ImageIO.write(image, "png", file)
      }
    }
  }

  @Test
  fun aLineWithNoCardOfItsNameAndNumberSaysSoAboveTheText() = runComposeUiTest {
    val text = "1 Charizard CEL 4"
    val state = state(text, isImportEnabled = false).copy(unmatchedLines = persistentListOf(text))
    setContent { DeckBoxTheme { DeckTextImporter(state, Modifier.requiredSize(400.dp, 800.dp).testTag(SCREEN)) } }

    onNodeWithText("No card has this name and number: $text").assertIsDisplayed()
      .assert(SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite))
    onNodeWithText(text).assertIsDisplayed()
    val image = onNodeWithTag(SCREEN).captureToImage().toAwtImage()
    val file = File("build/renders/importer-unmatched.png").apply { parentFile.mkdirs() }
    ImageIO.write(image, "png", file)
  }

  private fun state(text: String, isImportEnabled: Boolean) = DeckTextImporterUiState(
    textField = TextFieldValue(text),
    isLoading = false,
    isImportEnabled = isImportEnabled,
    eventSink = {},
  )

  private companion object {
    const val SCREEN = "screen"
  }
}
