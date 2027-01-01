package app.deckbox.ui.collection.cardeditor

import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.deckbox.common.test.fixtures.testPokemonCard
import app.deckbox.core.cards.Card
import app.deckbox.core.coroutines.LoadState
import app.deckbox.ui.collection.cardeditor.CardCollectionEditorUiEvent.Decrement
import app.deckbox.ui.collection.cardeditor.CardCollectionEditorUiEvent.Increment
import assertk.assertThat
import assertk.assertions.containsExactly
import java.io.File
import javax.imageio.ImageIO
import kotlin.test.Test

@OptIn(ExperimentalTestApi::class)
class CardCollectionEditorUiTest {

  private val events = mutableListOf<CardCollectionEditorUiEvent>()

  @Test
  fun aVariantIsNamedAndCounted() = runComposeUiTest {
    show(offered("reverseHolofoil", 12, 12), offered("pokeBallPattern", 3, 3))

    onNodeWithText("Reverse holofoil", ignoreCase = true).assertExists()
    onNodeWithText("Poke Ball Pattern").assertExists()
    onNodeWithText("12").assertExists()
    onNodeWithContentDescription("Charizard").assertTextEquals("15")
  }

  @Test
  fun aJapaneseCardIsNamedInBothLanguages() = runComposeUiTest {
    val card = testPokemonCard("sv3_ja-11", name = "ヒトカゲ", language = "ja")
    show(offered("normal", 1, 1), card = card.copy(nameEn = "Charmander"))

    onNodeWithText("ヒトカゲ, Charmander").assertTextEquals("ヒトカゲ, Charmander", "1")
  }

  @Test
  fun theButtonsNameTheirVariant() = runComposeUiTest {
    show(offered("normal", 1, 1), offered("holofoil", 1, 1))

    decrement(0).performClick()
    increment(1).performClick()

    assertThat(events).containsExactly(Decrement("normal"), Increment("holofoil"))
  }

  @Test
  fun onlyPlainCopiesCanBeRemoved() = runComposeUiTest {
    show(offered("normal", 0, 0), offered("holofoil", 2, 0), offered("other", 2, 1))

    decrement(0).assertIsNotEnabled()
    decrement(1).assertIsNotEnabled()
    decrement(2).assertIsEnabled()
    increment(1).assertIsEnabled()
  }

  @Test
  fun copiesOfAVariantTheCardNoLongerHasCanOnlyBeRemoved() = runComposeUiTest {
    show(VariantCount("oldName", 2, 2, isOffered = false))

    decrement(0).assertIsEnabled()
    increment(0).assertIsNotEnabled()
  }

  @Test
  fun everyVariantCanBeReachedInAShortWindow() = runComposeUiTest {
    show(*Array(6) { offered("pattern$it", 0, 0) }, height = 500.dp)

    increment(5).performScrollTo().performClick()

    assertThat(events).containsExactly(Increment("pattern5"))
  }

  @Test
  fun aFailedLoadSaysSoAndCanBeRetried() = runComposeUiTest {
    setContent {
      MaterialTheme {
        CardCollectionEditor(
          CardCollectionEditorUiState(card = null, variants = LoadState.Error, totalCount = 0, eventSink = events::add),
          Modifier.size(400.dp, 800.dp),
        )
      }
    }

    onNodeWithText("Uh-oh! Unable to load your collection").performScrollTo()
    onNodeWithText("Uh-oh! Unable to load your collection").assertIsDisplayed()
      .assert(SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite))
    onNodeWithText("Retry").performScrollTo().assertHasClickAction()
    val file = File("build/renders/collection-editor-failed.png").apply { parentFile.mkdirs() }
    ImageIO.write(onRoot().captureToImage().toAwtImage(), "png", file)
    onNodeWithText("Retry").performClick()

    assertThat(events).containsExactly(CardCollectionEditorUiEvent.Retry)
  }

  private fun offered(name: String, count: Int, plainCount: Int) =
    VariantCount(name, count, plainCount, isOffered = true)

  private fun ComposeUiTest.show(
    vararg variants: VariantCount,
    height: Dp = 1000.dp,
    card: Card = testPokemonCard("base1-4", name = "Charizard"),
  ) = setContent {
    MaterialTheme {
      CardCollectionEditor(
        CardCollectionEditorUiState(
          card = card.copy(images = emptyList()),
          variants = LoadState.Loaded(variants.toList()),
          totalCount = variants.sumOf { it.count },
          eventSink = events::add,
        ),
        Modifier.height(height),
      )
    }
  }

  private fun ComposeUiTest.decrement(row: Int) = button(row * 2)
  private fun ComposeUiTest.increment(row: Int) = button(row * 2 + 1)

  /** The buttons have no description, so they are found by their order: two for each row. */
  private fun ComposeUiTest.button(index: Int): SemanticsNodeInteraction =
    onAllNodes(hasClickAction() and !hasContentDescription("Charizard"))[index]
}
