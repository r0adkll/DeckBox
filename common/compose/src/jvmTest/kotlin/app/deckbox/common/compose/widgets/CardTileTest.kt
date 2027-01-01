package app.deckbox.common.compose.widgets

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isNotEqualTo
import kotlin.test.BeforeTest
import kotlin.test.Test

@OptIn(ExperimentalTestApi::class)
class CardTileTest {

  private val clicks = mutableListOf<String>()

  @BeforeTest
  fun setUp() = useTestImages()

  @Test
  fun aTileShowsTheFrontImage() = runComposeUiTest {
    val card = Loads.copy(images = NeverEnds.images.map { it.copy(type = "back") } + Loads.images)
    setScene { CardTile(card, onClick = {}) }

    waitUntil { onNodeWithContentDescription("Charizard").centerColor() == IMAGE_COLOR }
  }

  /** In place of an image that is loading, failed or missing. The names of these cards stay. */
  @Test
  fun aTileWithoutAnImageShowsACardBack() = listOf(NeverEnds, Fails, NoImage).forEach { card ->
    runComposeUiTest {
      setScene { CardTile(card, onClick = {}) }

      val center = onNodeWithContentDescription(card.name).centerColor()
      assertThat(center, card.name).isNotEqualTo(IMAGE_COLOR)
      assertThat(center, card.name).isNotEqualTo(backgroundColor())
    }
  }

  @Test
  fun aTileIsOneNodeWithItsNameAndCounts() = runComposeUiTest {
    setScene { CardTile(Loads, onClick = {}, count = 3, collected = 0) }

    onNodeWithContentDescription("Charizard").assertTextEquals("3", "0")
  }

  /** As text, because a content description cannot have a language. */
  @Test
  fun aTileNamesACardInBothLanguagesAndTagsThePrintedName() = runComposeUiTest {
    setScene { CardTile(Japanese, onClick = {}) }

    val name = onNode(hasText("リザードンex", substring = true))
      .assertTextEquals("リザードンex, Charizard ex")
      .fetchSemanticsNode().config[SemanticsProperties.Text].first()
    assertThat(name.japaneseText()).containsExactly("リザードンex")
  }

  @Test
  fun aTileWithoutAnEnglishNameHasThePrintedOneAlone() = listOf(null, " ").forEach { nameEn ->
    runComposeUiTest {
      setScene { CardTile(Japanese.copy(nameEn = nameEn), onClick = {}) }

      onNode(hasText("リザードンex", substring = true)).assertTextEquals("リザードンex")
    }
  }

  @Test
  fun aMixedListMarksOnlyTheCardsThatAreNotInEnglish() = runComposeUiTest {
    setScene {
      Row {
        CardTile(Japanese, onClick = {}, Modifier.width(100.dp), showLanguage = true)
        CardTile(Loads, onClick = {}, Modifier.width(100.dp), showLanguage = true)
      }
    }

    onNode(hasText("リザードンex", substring = true)).assertTextEquals("リザードンex, Charizard ex, Japanese")
    onNodeWithContentDescription("Charizard").assertTextEquals()
  }

  @Test
  fun aListInOneLanguageHasNoBadges() = runComposeUiTest {
    setScene { CardTile(Japanese, onClick = {}) }

    onNode(hasText("Japanese", substring = true)).assertDoesNotExist()
  }

  @Test
  fun theBadgeIsReadAsTheNameOfTheLanguage() = runComposeUiTest {
    setScene { LanguageBadge("ja") }

    onNodeWithContentDescription("Japanese").assertTextEquals()
  }

  @Test
  fun aTileCanBeClickedAndLongClicked() = runComposeUiTest {
    setScene { CardTile(Loads, onClick = { clicks += "click" }, onLongClick = { clicks += "long" }) }

    onNodeWithContentDescription("Charizard").performClick().performTouchInput { longClick() }

    assertThat(clicks).containsExactly("click", "long")
  }

  @Test
  fun aTileWhoseCardIsLoadingCannotBeClicked() = runComposeUiTest {
    setScene { CardTile(card = null, onClick = { clicks += "click" }) }

    onNodeWithContentDescription("Loading card").assertIsNotEnabled()
  }

  @Test
  fun anotherCardInTheSameTileShowsItsOwnImage() = runComposeUiTest {
    var card by mutableStateOf(Fails)
    setScene { CardTile(card, onClick = {}) }
    waitForIdle()

    card = Loads

    waitUntil { onNodeWithContentDescription("Charizard").centerColor() == IMAGE_COLOR }
  }

  private fun SemanticsNodeInteraction.centerColor(): Int {
    val pixels = captureToImage().toPixelMap()
    return pixels[pixels.width / 2, pixels.height / 2].toArgb()
  }

  private fun ComposeUiTest.backgroundColor(): Int {
    val pixels = onNode(isRoot()).captureToImage().toPixelMap()
    return pixels[pixels.width - 1, pixels.height - 1].toArgb()
  }
}
