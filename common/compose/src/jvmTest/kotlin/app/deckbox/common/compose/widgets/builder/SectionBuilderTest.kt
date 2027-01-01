package app.deckbox.common.compose.widgets.builder

import androidx.compose.material3.Text
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.TextFieldValue
import app.deckbox.common.compose.widgets.setScene
import app.deckbox.common.compose.widgets.useTestImages
import app.deckbox.core.coroutines.LoadState
import app.deckbox.games.api.DeckCounter
import app.deckbox.games.api.DeckSection
import app.deckbox.games.api.Label
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

@OptIn(ExperimentalTestApi::class)
class SectionBuilderTest {

  @BeforeTest
  fun setUp() = useTestImages()

  @Test
  fun aTapOnTheTotalShowsTheCountersOfTheGame() = runComposeUiTest {
    setBuilder()
    onNodeWithContentDescription("leaders").assertDoesNotExist()

    onNodeWithContentDescription("Cards").performClick()

    onNodeWithContentDescription("leaders").assertIsDisplayed()
    // It has no symbol
    onNodeWithContentDescription("rest").assertIsDisplayed()
  }

  @Test
  fun theHeaderShowsTheFormatAndWhetherThereAreProblems() = runComposeUiTest {
    setBuilder(mark = BuilderMark.Problems, format = Label("standard"))

    onNodeWithText("STANDARD").assertIsDisplayed()
    onNodeWithContentDescription("Has problems").assertIsDisplayed()
  }

  @Test
  fun aDeckThatWasOnlyNotCheckedIsNotSaidToHaveProblems() = runComposeUiTest {
    setBuilder(mark = BuilderMark.Unchecked)

    onNodeWithContentDescription("Not checked").assertIsDisplayed()
    onNodeWithContentDescription("Has problems").assertDoesNotExist()
  }

  @Test
  fun aDeckWithoutAMarkHasNone() = runComposeUiTest {
    setBuilder()

    onNodeWithContentDescription("Not checked").assertDoesNotExist()
    onNodeWithContentDescription("Has problems").assertDoesNotExist()
  }

  @Test
  fun editingStartsFromTheAppBarOrALongClickAndHidesTheButton() = runComposeUiTest {
    setBuilder()

    onNodeWithContentDescription("Charizard").performTouchInput { longClick() }

    onNodeWithContentDescription("Add a copy of Charizard").assertIsDisplayed()
    onNodeWithText("Add cards").assertDoesNotExist()
  }

  @Test
  fun aTapOnTheTitleOpensTheSheetAtTheName() = runComposeUiTest {
    setBuilder()

    onNodeWithText("Untitled").performClick()

    onNodeWithText("My deck").assertIsDisplayed().assertIsFocused()
  }

  @Test
  fun aLoadingOrFailedDeckShowsNoSections() = listOf(LoadState.Loading, LoadState.Error).forEach { state ->
    runComposeUiTest {
      setBuilder(state)

      onNodeWithText("CREATURES").assertDoesNotExist()
      onNodeWithText("Add cards").assertIsDisplayed()
    }
  }

  private fun ComposeUiTest.setBuilder(
    sections: LoadState<out ImmutableList<DeckSection>> = LoadState.Loaded(persistentListOf(Creatures)),
    mark: BuilderMark? = null,
    format: Label? = null,
  ) = setScene {
    SectionBuilder(
      sections = sections,
      counters = persistentListOf(
        DeckCounter(Label("leaders"), "crown", 1),
        DeckCounter(Label("rest"), symbol = null, count = 5),
      ),
      slots = TestSlots,
      title = AnnotatedString("Untitled"),
      name = TextFieldValue("My deck"),
      onNameChange = {},
      onNavClick = {},
      onCardClick = {},
      onAddCardClick = {},
      onRemoveCardClick = {},
      errorMessage = "",
      onRetry = {},
      floatingActionButton = { Text("Add cards") },
      mark = mark,
      format = format,
    )
  }
}
