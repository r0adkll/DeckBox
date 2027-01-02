package app.deckbox.ui.browse

import androidx.compose.runtime.saveable.SaveableStateRegistry
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.unit.Dp
import app.deckbox.backend.contract.CardDto
import app.deckbox.backend.contract.PageDto
import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isLessThan
import kotlin.test.Test
import kotlinx.coroutines.CompletableDeferred

/** What Browse shows and says while filters are removed under the search bar. */
@OptIn(ExperimentalTestApi::class)
class BrowseFiltersTest : BrowseScreenTest() {

  @Test
  fun theTextOfAnEmptyResultStaysUntilTheNextSearch() = filteredTest(rare) {
    api.onSearchCards = { Result.success(answer(it).getOrThrow().of(0)) }
    filterInSheet(common)
    awaitText("No cards found")

    remove("Rarity: Common")
    pass(300)
    onNodeWithText("No cards found").assertExists()
    onNode(everythingIsEmpty).assertDoesNotExist()

    pass(PAUSE)
    awaitNode(everythingIsEmpty)
    onNodeWithText("No cards found").assertDoesNotExist()
  }

  /** Otherwise the second tap of a double tap would be on a card, which the card picker adds. */
  @Test
  fun theCardsMoveUpOnceTheNextOnesAreThere() = filteredTest(common) {
    val gate = CompletableDeferred<Unit>()
    api.onSearchCards = { call -> gate.await().let { answer(call) } }
    val before = topOf("Common 1")

    remove("Rarity: Common")
    pass(300)
    assertThat(topOf("Common 1")).isEqualTo(before)

    pass(PAUSE)
    waitUntil(timeoutMillis = TIMEOUT) { api.calls.size == 1 }
    gate.complete(Unit)
    awaitResults("all")
    pass(50)
    assertThat(topOf("all 1")).isLessThan(before)
  }

  @Test
  fun theNumberOfCardsIsReadOutAfterARemoval() {
    for ((count, text) in mapOf(240 to "240 cards found", 1 to "1 card found", 0 to "No cards found")) {
      filteredTest(common) {
        api.onSearchCards = { Result.success(answer(it).getOrThrow().of(count)) }
        remove("Rarity: Common")
        pass(300)
        onNode(announced("Filter removed")).assertExists()
        onNode(announced(text)).assertDoesNotExist()

        pass(PAUSE)
        awaitNode(announced(text))
      }
    }
  }

  @Test
  fun theNumberOfCardsIsReadOutAfterClearAll() = filteredTest(common, rare) {
    onNodeWithText("Clear all").performClick()
    pass(PAUSE)
    awaitNode(announced("2 cards found"))
    onNode(announced("Filter removed")).assertDoesNotExist()

    // Not of the cards that come after them
    api.onSearchCards = { Result.success(answer(it).getOrThrow().of(1)) }
    filterInSheet(rare)
    awaitResults("Rare")
    onNode(announced("2 cards found")).assertDoesNotExist()
  }

  @Test
  fun nothingIsReadOutWithoutASearchThatFollowsARemoval() = filteredTest(common, rare) {
    onNodeWithText("Clear all").performClick()
    pass(100)
    onNodeWithText("Undo").performClick()
    pass(PAUSE)
    type("char")
    pass(PAUSE)
    awaitResults("char Common Rare")
    repeat(3) {
      settle()
      pass(200)
      onNode(announced("2 cards found")).assertDoesNotExist()
    }
  }

  @Test
  fun theFocusGoesToTheFilterButtonAfterTheLastChip() = filteredTest(common) {
    onNodeWithContentDescription("Remove filter: Rarity: Common").requestFocus()
    onRoot().performKeyInput { pressKey(Key.Delete) }
    pass(50)
    onNodeWithContentDescription("Filter the list of cards").assertIsFocused()
  }

  /** As when the user comes back from a card that they opened in the pause. */
  @Test
  fun aPendingSearchGoesOnWhenTheScreenComesBack() {
    val before = SaveableStateRegistry(restoredValues = null, canBeSaved = { true })
    filteredTest(common, registry = before) {
      type("char")
      remove("Rarity: Common")
      val saved = before.performSave()
      isShown = false
      pass(PAUSE)
      registry = SaveableStateRegistry(restoredValues = saved, canBeSaved = { true })
      isShown = true
      pass(50)

      onNode(hasSetTextAction()).assertTextEquals("char")
      awaitResults("Common")
      assertThat(api.calls.size).isEqualTo(0)
      pass(PAUSE)
      awaitResults("char")
      assertThat(api.calls.size).isEqualTo(1)
    }
  }

  private val everythingIsEmpty = hasText("A Snorlax has blocked the path.", substring = true)

  private fun announced(text: String) = hasContentDescription(text) and
    SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite)

  private fun ComposeUiTest.topOf(card: String): Dp = onNodeWithContentDescription(card).getBoundsInRoot().top

  /** As if it were the first page of [count] cards. */
  private fun PageDto<CardDto>.of(count: Int) =
    copy(items = items.take(count), count = minOf(count, items.size), totalCount = count)
}
