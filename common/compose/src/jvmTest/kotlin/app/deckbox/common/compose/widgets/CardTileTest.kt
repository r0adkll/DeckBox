package app.deckbox.common.compose.widgets

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.v2.runComposeUiTest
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
    setScene { CardTile(Japanese, onClick = {}, count = 3, collected = 0) }

    onNodeWithContentDescription("リザードンex").assertTextEquals("3", "0")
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
