package app.deckbox.common.compose.widgets

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isGreaterThan
import kotlin.test.Test
import kotlinx.collections.immutable.persistentListOf

@OptIn(ExperimentalTestApi::class)
class ChoiceSwitchTest {

  private var selected by mutableStateOf("Printed")

  @Test
  fun itIsANamedGroupInWhichOneOptionIsSelected() = listOf(Wide, Narrow).forEach { width ->
    runComposeUiTest {
      selected = "Printed"
      setSwitch(width)

      onAllNodes(isSelectable() and hasAnyAncestor(hasContentDescription("Card text") and isGroup)).assertCountEquals(2)
      onNodeWithText("Printed").assertIsSelected()
      onNodeWithText("English").assertIsNotSelected().performClick()
      onNodeWithText("English").assertIsSelected()
      onNodeWithText("Printed").assertIsNotSelected()
    }
  }

  @Test
  fun theOptionsAreStackedWhenTheyDoNotFitBesideEachOther() {
    runComposeUiTest {
      setSwitch(Wide)
      assertThat(top("English")).isEqualTo(top("Printed"))
    }
    runComposeUiTest {
      setSwitch(Narrow)
      assertThat(top("English")).isGreaterThan(top("Printed"))
    }
  }

  private fun ComposeUiTest.top(text: String) = onNodeWithText(text).getBoundsInRoot().top.value

  private fun ComposeUiTest.setSwitch(width: Dp) = setScene {
    Box {
      ChoiceSwitch(
        name = "Card text",
        options = persistentListOf("Printed", "English"),
        selected = selected,
        onSelect = { selected = it },
        label = { AnnotatedString(it) },
        modifier = Modifier.width(width),
      )
    }
  }

  private companion object {
    val Wide = 360.dp
    val Narrow = 150.dp
    val isGroup = SemanticsMatcher.keyIsDefined(SemanticsProperties.SelectableGroup)
  }
}
