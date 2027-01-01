package app.deckbox.common.compose.widgets

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.width
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEqualTo
import assertk.assertions.isGreaterThan
import assertk.assertions.isNull
import java.io.File
import javax.imageio.ImageIO
import kotlin.test.Test
import kotlinx.collections.immutable.persistentListOf

/** Also writes what it draws to `build/renders`. */
@OptIn(ExperimentalTestApi::class)
class LanguageScopeSwitchTest {

  private var scope by mutableStateOf(LanguageScope(persistentListOf("en", "ja"), selected = "en"))

  @Test
  fun thereIsNoScopeWithOneLanguage() {
    assertThat(LanguageScope.of(setOf("en"), selected = "en")).isNull()
    assertThat(LanguageScope.of(setOf("en", "ja"), selected = "ja"))
      .isEqualTo(LanguageScope(persistentListOf("en", "ja"), selected = "ja"))
  }

  @Test
  fun itIsANamedGroupThatSaysWhichLanguageIsSelected() = runComposeUiTest {
    setSwitch()

    val isGroup = SemanticsMatcher.keyIsDefined(SemanticsProperties.SelectableGroup)
    onAllNodes(isSelectable() and hasAnyAncestor(hasContentDescription("Card language") and isGroup))
      .assertCountEquals(2)
    onNodeWithText("English").assertIsSelected()
    onNodeWithText("日本語").assertIsNotSelected().performClick()
    onNodeWithText("日本語").assertIsSelected()
    onNodeWithText("English").assertIsNotSelected()
  }

  @Test
  fun theJapaneseNameIsTaggedAsJapanese() = runComposeUiTest {
    setSwitch()

    fun japanese(text: String) =
      onNodeWithText(text).fetchSemanticsNode().config[SemanticsProperties.Text].flatMap { it.japaneseText() }
    assertThat(japanese("日本語")).containsExactly("日本語")
    assertThat(japanese("English")).isEqualTo(emptyList())
  }

  @Test
  fun theSegmentsGrowWithTheTextAndThenStack() {
    val widths = listOf(1f, 2f).map { fontScale ->
      var width = 0.dp
      runComposeUiTest {
        setSwitch(fontScale)
        assertThat(top("日本語")).isEqualTo(top("English"))
        width = onNodeWithText("English").getBoundsInRoot().width
        render("language-scope-$fontScale")
      }
      width
    }
    assertThat(widths[1]).isGreaterThan(widths[0])

    runComposeUiTest {
      setSwitch(fontScale = 2f, width = 240.dp)
      assertThat(top("日本語")).isGreaterThan(top("English"))
      render("language-scope-2.0-narrow")
    }
  }

  private fun ComposeUiTest.top(text: String) = onNodeWithText(text).getBoundsInRoot().top

  private fun ComposeUiTest.setSwitch(fontScale: Float = 1f, width: Dp = 360.dp) = setScene {
    CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale)) {
      Box(Modifier.testTag(SWITCH)) {
        LanguageScopeSwitch(scope, onLanguageChange = { scope = scope.copy(selected = it) }, Modifier.width(width))
      }
    }
  }

  private fun ComposeUiTest.render(name: String) {
    val image = onNodeWithTag(SWITCH).captureToImage().toAwtImage()
    ImageIO.write(image, "png", File("build/renders/$name.png").apply { parentFile.mkdirs() })
  }

  private companion object {
    const val SWITCH = "switch"
  }
}
