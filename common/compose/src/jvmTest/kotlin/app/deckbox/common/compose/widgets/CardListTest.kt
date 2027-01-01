package app.deckbox.common.compose.widgets

import androidx.compose.material3.Text
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.text.intl.LocaleList
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEqualTo
import kotlin.test.BeforeTest
import kotlin.test.Test

@OptIn(ExperimentalTestApi::class)
class CardListTest {

  @BeforeTest
  fun setUp() = useTestImages()

  @Test
  fun aRowNamesTheCardAndCanBeClicked() = runComposeUiTest {
    val clicks = mutableListOf<String>()
    setScene {
      CardList(listOf(Loads, Japanese), onClick = { clicks += it.name }, trailingContent = { Text("×${it.number}") })
    }

    onNode(hasText("Charizard")).assertTextEquals("Charizard", "base1 · 4", "×4").performClick()
    onNode(hasText("リザードンex")).assertTextEquals("リザードンex", "Charizard ex · sv3_ja · 66", "×66")
    assertThat(clicks).containsExactly("Charizard")
  }

  @Test
  fun aPrintedNameIsTaggedWithItsLanguage() = runComposeUiTest {
    setScene { CardList(listOf(Japanese), onClick = {}) }

    val name = onNode(hasText("リザードンex")).fetchSemanticsNode().config[SemanticsProperties.Text].first()
    assertThat(name.spanStyles.single().item.localeList).isEqualTo(LocaleList("ja"))
  }
}
