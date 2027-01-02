package app.deckbox.common.compose.widgets

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher.Companion.expectValue
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.v2.runComposeUiTest
import app.deckbox.common.compose.widgets.RetryOption.Costs
import app.deckbox.common.compose.widgets.RetryOption.Precision
import assertk.assertThat
import assertk.assertions.isEqualTo
import kotlin.test.Test

/** Design 0005, Appendix E, "Retry, in direct mode". */
@OptIn(ExperimentalTestApi::class)
class RetryOptionTest {

  /** The name of the button is what a screen reader says. */
  @Test
  fun theButtonIsNamedByItsCostAndWorksWithTheKeyboard() {
    val names = mapOf(
      RetryOption.Free to "Retry",
      Costs(1) to "Retry · 1 credit",
      Costs(2) to "Retry · 2 credits",
      Costs(1, Precision.About) to "Retry · about 1 credit",
      Costs(3, Precision.About) to "Retry · about 3 credits",
      Costs(1, Precision.AtLeast) to "Retry · at least 1 credit",
      Costs(2, Precision.AtLeast) to "Retry · at least 2 credits",
    )
    for ((retry, name) in names) {
      var tries = 0
      runComposeUiTest {
        setContent { CatalogErrorView(CatalogStatus(), "Failed", { tries++ }, {}, retry = retry) }

        onNode(hasClickAction())
          .assertTextEquals(name)
          .assert(expectValue(SemanticsProperties.Role, Role.Button))
          .requestFocus()
          .assertIsFocused()
          .performKeyInput { pressKey(Key.Enter) }
      }
      assertThat(tries).isEqualTo(1)
    }
  }

  @Test
  fun aFailureThatWouldRepeatItselfHasNoButtonAndIsNotHiddenByABlock() {
    for (blocked in listOf(null, CatalogNotice.NoKey, CatalogNotice.LimitReached)) {
      runComposeUiTest {
        val status = CatalogStatus(blocked, canOpenSettings = true)
        setContent { CatalogErrorView(status, "Failed", {}, {}, retry = RetryOption.None) }

        onNodeWithText("Failed").assert(expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite))
        onAllNodes(hasClickAction()).assertCountEquals(0)
      }
    }
  }
}
