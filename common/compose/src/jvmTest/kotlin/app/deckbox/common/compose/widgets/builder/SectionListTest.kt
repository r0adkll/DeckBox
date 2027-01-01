package app.deckbox.common.compose.widgets.builder

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.v2.runComposeUiTest
import app.deckbox.common.compose.widgets.Fails
import app.deckbox.common.compose.widgets.Japanese
import app.deckbox.common.compose.widgets.Loads
import app.deckbox.common.compose.widgets.NoImage
import app.deckbox.common.compose.widgets.japaneseText
import app.deckbox.common.compose.widgets.setScene
import app.deckbox.common.compose.widgets.useTestImages
import app.deckbox.core.cards.Card
import app.deckbox.core.cards.stack
import app.deckbox.games.api.DeckItem
import app.deckbox.games.api.DeckSection
import app.deckbox.games.api.DeckTip
import app.deckbox.games.api.Label
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEqualTo
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableMap

@OptIn(ExperimentalTestApi::class)
class SectionListTest {

  private val events = mutableListOf<String>()

  @BeforeTest
  fun setUp() = useTestImages()

  @Test
  fun aSectionShowsItsLabelItsCopiesAndItsCards() = runComposeUiTest {
    setList(Creatures)

    onNodeWithText("CREATURES").assertTextEquals("CREATURES", "6")
    onNodeWithContentDescription("Charizard").assertTextEquals("2")
    // A single copy has no number
    onNodeWithText("リザードンex, Charizard ex, Japanese").assertIsDisplayed()
      .assertTextEquals("リザードンex, Charizard ex, Japanese")
  }

  @Test
  fun anEmptySectionShowsItsTipAndIsLeftOutWithoutOne() = runComposeUiTest {
    setList(EmptyWithTip, EmptyWithoutTip)

    onNodeWithText("SPELLS").assertTextEquals("SPELLS", "0")
    onNodeWithText("spells-tip title").assertIsDisplayed()
    onNodeWithText("Line two").assertIsDisplayed()
    onNodeWithText("OTHER").assertDoesNotExist()
  }

  @Test
  fun withTipsOffAnEmptySectionIsLeftOut() = runComposeUiTest {
    setList(Creatures, EmptyWithTip, showTips = false)

    onNodeWithText("CREATURES").assertIsDisplayed()
    onNodeWithText("SPELLS").assertDoesNotExist()
    onNodeWithText("spells-tip title").assertDoesNotExist()
  }

  @Test
  fun theButtonOfATipOpensItsPicker() = runComposeUiTest {
    setList(EmptyWithTip)

    onNodeWithText("spells-tip action").performClick()

    assertThat(events).containsExactly("tip spell-picker")
  }

  @Test
  fun aTipWithoutAPickerHasNoButton() = runComposeUiTest {
    setList(section("spells", tip = DeckTip(Label("spells-tip"), pickerId = null)))

    onNodeWithText("spells-tip title").assertIsDisplayed()
    onNodeWithText("spells-tip action").assertDoesNotExist()
  }

  @Test
  fun aSuggestionWhoseCardIsStoredAddsItsCopies() = runComposeUiTest {
    setList(EmptyWithTip, stored = listOf(NoImage))

    onNodeWithText("suggest 5").assertHasClickAction().performClick()

    assertThat(events).containsExactly("suggestion 5 ${NoImage.key.value}")
  }

  @Test
  fun aSuggestionWhoseCardIsNotStoredIsTextOnly() = runComposeUiTest {
    setList(EmptyWithTip, stored = listOf(Loads))

    onNodeWithText("suggest 5").assertIsDisplayed().assertHasNoClickAction()
  }

  @Test
  fun cardsInAndOutOfAGroupCanBeClicked() = runComposeUiTest {
    setList(Creatures, section("spells", DeckItem.Single(NoImage.stack())))

    onNodeWithContentDescription("Charizard").performClick()
    onNodeWithContentDescription("Hitmonchan").performTouchInput { longClick() }

    assertThat(events).containsExactly("click Charizard", "long Hitmonchan")
  }

  @Test
  fun whileEditingEachCardCanBeAddedAndRemoved() = runComposeUiTest {
    setList(Creatures, isEditing = true)

    onNodeWithContentDescription("Add a copy of Charizard").performClick()
    onNodeWithContentDescription("Remove a copy of Charizard").performClick()

    assertThat(events).containsExactly("add Charizard", "remove Charizard")
  }

  @Test
  fun theButtonsOfAJapaneseCardNameItInBothLanguages() = runComposeUiTest {
    setList(section("creatures", DeckItem.Single(Japanese.stack())), isEditing = true)

    val add = onNodeWithText("Add a copy of リザードンex, Charizard ex")
    assertThat(add.fetchSemanticsNode().config[SemanticsProperties.Text].single().japaneseText())
      .containsExactly("リザードンex")
    add.performClick()
    onNodeWithText("Remove a copy of リザードンex, Charizard ex").performClick()

    assertThat(events).containsExactly("add リザードンex", "remove リザードンex")
  }

  /** Otherwise a group would lose its scroll position when a copy is added. */
  @Test
  fun itemsKeepTheirIdsWhenCountsChange() {
    val changed = section(
      "creatures",
      DeckItem.Group(listOf(listOf(Loads.stack(4)), listOf(Fails.stack(1)))),
    )

    assertThat(ids(changed)).isEqualTo(ids(Creatures))
  }

  private fun ids(section: DeckSection) = builderItems(listOf(section), showTips = true).map { it.id }

  private fun ComposeUiTest.setList(
    vararg sections: DeckSection,
    isEditing: Boolean = false,
    showTips: Boolean = true,
    stored: List<Card> = emptyList(),
  ) = setScene {
    SectionList(
      sections = sections.toList().toImmutableList(),
      slots = TestSlots,
      onCardClick = { events += "click ${it.card.name}" },
      isEditing = isEditing,
      onCardLongClick = { events += "long ${it.card.name}" },
      onAddCardClick = { events += "add ${it.card.name}" },
      onRemoveCardClick = { events += "remove ${it.card.name}" },
      onTipClick = if (showTips) ({ events += "tip ${it.pickerId}" }) else null,
      suggestedCards = stored.associateBy { it.key }.toImmutableMap(),
      onSuggestionClick = { events += "suggestion ${it.count} ${it.card.value}" },
    )
  }
}
