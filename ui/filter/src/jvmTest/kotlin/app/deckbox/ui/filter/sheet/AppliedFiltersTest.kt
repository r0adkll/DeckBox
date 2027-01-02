package app.deckbox.ui.filter.sheet

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import app.deckbox.backend.contract.search.PokemonFieldIds
import app.deckbox.backend.contract.search.PokemonSearchSchema
import app.deckbox.common.compose.theme.DeckBoxTheme
import app.deckbox.core.cards.Expansion
import app.deckbox.core.catalog.CatalogMode
import app.deckbox.core.games.Game
import app.deckbox.games.api.ui.GameScope
import app.deckbox.games.api.ui.LocalGameUis
import app.deckbox.games.pokemon.impl.PokemonGameDefinition
import app.deckbox.games.pokemon.ui.PokemonGameUi
import app.deckbox.ui.filter.sheet.FieldSelection.Range
import app.deckbox.ui.filter.sheet.FieldSelection.Text
import app.deckbox.ui.filter.sheet.FieldSelection.Values
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEqualTo
import assertk.assertions.isGreaterThanOrEqualTo
import kotlin.test.Test

/** The chips under a search bar, with the real presenter and Pokémon's wording. */
@OptIn(ExperimentalTestApi::class)
class AppliedFiltersTest {

  private val english = expansion("sv3").copy(name = "Obsidian Flames", nameEn = "Obsidian Flames")
  private val japanese = expansion("sv3_ja", "ja").copy(name = "黒炎の支配者", nameEn = "Ruler of the Black Flame")

  private var expansions: List<Expansion>? = listOf(english, japanese)
  private var language by mutableStateOf("en")
  private var mode by mutableStateOf(CatalogMode.Backend)
  private lateinit var state: FilterUiState

  // region Wording

  @Test
  fun `a chip says its field and what is selected`() {
    val wordings = mapOf(
      (PokemonFieldIds.SUPERTYPE to Values(setOf("Trainer"))) to "Card type: Trainer",
      (PokemonFieldIds.TYPES to Values(setOf("Fire"))) to "Type: Fire",
      (PokemonFieldIds.SUBTYPES to Values(setOf("Stage 1"))) to "Subtype: Stage 1",
      (PokemonFieldIds.RARITY to Values(setOf("Common"))) to "Rarity: Common",
      (PokemonFieldIds.WEAKNESSES to Values(setOf("Water"))) to "Weakness: Water",
      (PokemonFieldIds.RESISTANCES to Values(setOf("Metal"))) to "Resistance: Metal",
      (PokemonFieldIds.TYPES to Values(setOf("Aether"))) to "Type: Aether",
      (PokemonFieldIds.HP to Range(60.0, 120.0)) to "HP: 60 to 120",
      (PokemonFieldIds.HP to Range(200.0, 100.0)) to "HP: 200 to 100",
      (PokemonFieldIds.HP to Range(min = 100.0)) to "HP: 100 or more",
      (PokemonFieldIds.RETREAT_COST to Range(max = 1.0)) to "Retreat cost: 1 or less",
      (PokemonFieldIds.ATTACK_COST to Range(2.0, 2.0)) to "Attack cost: 2",
      (PokemonFieldIds.EVOLVES_FROM to Text(" char ")) to "Evolves from: “char”",
      (PokemonFieldIds.EXPANSION to Values(setOf("sv3"))) to "Expansion: Obsidian Flames",
      (PokemonFieldIds.EXPANSION to Values(setOf("gone"))) to "Expansion: gone",
    )
    for ((selection, text) in wordings) {
      val (shown, spoken) = textOf(selection)
      assertThat(shown).isEqualTo(AnnotatedString(text))
      assertThat(spoken).isEqualTo(AnnotatedString(text))
    }
  }

  @Test
  fun `in backend mode attack damage has a chip`() = runComposeUiTest {
    setRow(damageAndHp)

    onNodeWithContentDescription("Remove filter: Attack damage: 100 or more").assertExists()
    onNodeWithContentDescription("Remove filter: HP: 60 or more").assertExists()
  }

  @Test
  fun `in direct mode an applied attack damage filter has no chip`() = runComposeUiTest {
    setRow(damageAndHp)

    mode = CatalogMode.Direct
    waitForIdle()

    onNodeWithContentDescription("Remove filter: Attack damage: 100 or more").assertDoesNotExist()
    onNodeWithContentDescription("Remove filter: HP: 60 or more").assertExists()
    assertThat(state.applied.selections.keys).isEqualTo(setOf(PokemonFieldIds.HP))
  }

  @Test
  fun `a field that the game does not present has its id`() = runComposeUiTest {
    lateinit var text: AnnotatedString
    setContent { App { text = AppliedFilter("foil", labelKey = null, AppliedFilter.Value.Option("Yes")).text() } }
    waitForIdle()
    assertThat(text.text).isEqualTo("foil: Yes")
  }

  @Test
  fun `a Japanese expansion is tagged and its English name is only read out`() {
    val (shown, spoken) = textOf(PokemonFieldIds.EXPANSION to Values(setOf("sv3_ja")))

    assertThat(shown.text).isEqualTo("Expansion: 黒炎の支配者")
    assertThat(spoken.text).isEqualTo("Expansion: 黒炎の支配者, Ruler of the Black Flame")
    for (text in listOf(shown, spoken)) {
      val tagged = text.spanStyles.single { it.item.localeList == LocaleList("ja") }
      assertThat(text.text.substring(tagged.start, tagged.end)).isEqualTo("黒炎の支配者")
    }
  }

  @Test
  fun `an expansion has no name until the stored list is read`() {
    expansions = null
    assertThat(textOf(PokemonFieldIds.EXPANSION to Values(setOf("sv3"))).first.text).isEqualTo("Expansion: …")
  }

  // endregion

  // region The row

  @Test
  fun `a chip is a button in a named group`() = runComposeUiTest {
    setRow(rarities(1))

    onNodeWithContentDescription("Remove filter: Rarity: Common")
      .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
      .assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.Selected))
      .assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.ToggleableState))
    onNodeWithContentDescription("Applied filters").assertExists()
    onNodeWithText("Clear all").assertDoesNotExist()
  }

  @Test
  fun `everything is large enough to touch`() {
    for (fontScale in listOf(1f, 2f)) {
      runComposeUiTest {
        setRow(mapOf(PokemonFieldIds.HP to Range(1.0, 1.0), PokemonFieldIds.TYPES to Values(setOf("Fire"))), fontScale)

        val clearAll = if (fontScale == 1f) hasText("Clear all") else hasContentDescription("Clear all")
        for (matcher in listOf(hasContentDescription("Remove filter: HP: 1"), clearAll)) {
          val bounds = onNode(matcher).fetchSemanticsNode().touchBoundsInRoot
          assertThat(bounds.height).isGreaterThanOrEqualTo(48f)
          assertThat(bounds.width).isGreaterThanOrEqualTo(48f)
        }
      }
    }
  }

  @Test
  fun `clear all stays in view beside chips that scroll`() = runComposeUiTest {
    setRow(rarities(8))
    val last = onNodeWithContentDescription("Remove filter: Rarity: ${Rarities[7]}")

    onNodeWithText("Clear all").assertIsDisplayed()
    last.assertIsNotDisplayed()

    onNodeWithContentDescription("Applied filters").performMouseInput {
      moveTo(Offset(50f, height / 2f))
      repeat(60) { scroll(1f) }
    }
    waitForIdle()
    last.assertIsDisplayed()
    onNodeWithText("Clear all").assertIsDisplayed()
  }

  @Test
  fun `a long name is cut at the width of the row`() = runComposeUiTest {
    expansions = listOf(english.copy(name = "A very long name ".repeat(20).trim()))
    setRow(mapOf(PokemonFieldIds.EXPANSION to Values(setOf("sv3"))))

    val bounds = onNodeWithContentDescription("Remove filter: Expansion: A very long", substring = true)
      .getBoundsInRoot()
    assertThat(bounds.width).isEqualTo(Width)
    assertThat(bounds.height).isEqualTo(32.dp)
  }

  @Test
  fun `the row keeps its height when it is empty`() = runComposeUiTest {
    setRow(rarities(1))
    val before = onNodeWithTag(ROW).getBoundsInRoot()
    remove("Common")
    assertThat(onNodeWithTag(ROW).getBoundsInRoot()).isEqualTo(before)
    onNodeWithContentDescription("Applied filters").assertDoesNotExist()
  }

  // endregion

  // region Removing

  @Test
  fun `a double tap removes one filter`() = runComposeUiTest {
    setRow(rarities(3))
    val place = onNodeWithContentDescription("Remove filter: Rarity: Common").getBoundsInRoot()
    fun tap() = onRoot().performTouchInput { click(Offset((place.left + 30.dp).toPx(), (place.top + 24.dp).toPx())) }

    tap()
    mainClock.advanceTimeBy(100)
    tap()
    waitForIdle()
    assertApplied(1, 2)

    mainClock.advanceTimeBy(400)
    tap()
    waitForIdle()
    assertApplied(2)
  }

  @Test
  fun `each key removes its chip and the focus moves on`() {
    for (key in listOf(Key.Enter, Key.NumPadEnter, Key.Spacebar, Key.Delete, Key.Backspace)) {
      runComposeUiTest {
        setRow(rarities(3))
        press("Common", key)
        assertApplied(1, 2)
        chip(1).assertIsFocused()

        // The last has nothing after it
        press(Rarities[2], key)
        assertApplied(1)
        chip(1).assertIsFocused()

        press(Rarities[1], key)
        assertApplied()
        onNodeWithTag(BUTTON).assertIsFocused()
      }
    }
  }

  @Test
  fun `a held key removes one filter`() {
    for (key in listOf(Key.Enter, Key.Spacebar, Key.Delete, Key.Backspace)) {
      runComposeUiTest {
        setRow(rarities(3))
        chip(0).requestFocus()
        // The test repeats the key as a keyboard does
        onRoot().performKeyInput {
          keyDown(key)
          advanceEventTime(2_000)
          keyUp(key)
        }
        waitForIdle()
        assertApplied(1, 2)
      }
    }
  }

  @Test
  fun `a screen reader moves the focus on and a tap does not`() = runComposeUiTest {
    setRow(rarities(3))
    chip(0).performSemanticsAction(SemanticsActions.OnClick)
    waitForIdle()
    assertApplied(1, 2)
    chip(1).assertIsFocused()

    onNodeWithTag(FIELD).requestFocus()
    mainClock.advanceTimeBy(400)
    chip(1).performClick()
    waitForIdle()
    assertApplied(2)
    chip(2).assertIsNotFocused()
  }

  @Test
  fun `clear all moves the focus to the filter button unless it was tapped`() {
    runComposeUiTest {
      setRow(rarities(2))
      onNodeWithText("Clear all").requestFocus()
      // These two only remove chips
      onRoot().performKeyInput { pressKey(Key.Delete) }
      onRoot().performKeyInput { pressKey(Key.Backspace) }
      waitForIdle()
      assertApplied(0, 1)
      onRoot().performKeyInput { pressKey(Key.Enter) }
      waitForIdle()
      assertApplied()
      onNodeWithTag(BUTTON).assertIsFocused()
    }
    runComposeUiTest {
      setRow(rarities(2))
      onNodeWithText("Clear all").performSemanticsAction(SemanticsActions.OnClick)
      waitForIdle()
      assertApplied()
      onNodeWithTag(BUTTON).assertIsFocused()
    }
    runComposeUiTest {
      setRow(rarities(2))
      onNodeWithText("Clear all").performClick()
      waitForIdle()
      assertApplied()
      onNodeWithTag(BUTTON).assertIsNotFocused()
    }
  }

  @Test
  fun `the keyboard goes through the chips to clear all and the row follows`() = runComposeUiTest {
    setRow(rarities(8))
    onNodeWithTag(BUTTON).requestFocus()
    repeat(8) { index ->
      onRoot().performKeyInput { pressKey(Key.Tab) }
      waitForIdle()
      chip(index).assertIsFocused().assertIsDisplayed()
    }
    onRoot().performKeyInput { pressKey(Key.Tab) }
    onNodeWithText("Clear all").assertIsFocused()
  }

  // endregion

  // region Undo and announcements

  @Test
  fun `clear all can be undone for ten seconds`() = runComposeUiTest {
    setRow(rarities(3))
    onNodeWithText("Clear all").performClick()
    waitForIdle()
    onNodeWithText("Filters cleared").assertExists()
    onNodeWithText("Undo").performClick()
    waitForIdle()
    assertApplied(0, 1, 2)
    onNodeWithText("Filters cleared").assertDoesNotExist()

    onNodeWithText("Clear all").performClick()
    mainClock.advanceTimeBy(9_500)
    onNodeWithText("Filters cleared").assertExists()
    mainClock.advanceTimeBy(1_500)
    waitForIdle()
    onNodeWithText("Filters cleared").assertDoesNotExist()
    assertThat(state.canUndoClear).isEqualTo(false)
    assertApplied()
  }

  @Test
  fun `another change closes the offer to undo`() {
    val changes = listOf<() -> Unit>(
      { language = "ja" },
      { state.eventSink(FilterUiEvent.Select(PokemonFieldIds.HP, Range(min = 60.0))) },
    )
    for (change in changes) {
      language = "en"
      runComposeUiTest {
        setRow(rarities(3))
        onNodeWithText("Clear all").performClick()
        waitForIdle()
        onNodeWithText("Undo").assertExists()
        change()
        waitForIdle()
        mainClock.advanceTimeBy(500)
        onNodeWithText("Undo").assertDoesNotExist()
      }
    }
  }

  @Test
  fun `each removal is announced and clear all is not`() = runComposeUiTest {
    setRow(rarities(4))
    onNode(removed).assertDoesNotExist()
    repeat(2) { index ->
      chip(index).performClick()
      mainClock.advanceTimeBy(50)
      // Gone for a moment, so that the same words again are a change
      onNode(removed).assertDoesNotExist()
      mainClock.advanceTimeBy(350)
      onNode(removed).assertExists()
    }
    mainClock.advanceTimeBy(6_000)
    onNode(removed).assertDoesNotExist()

    onNodeWithText("Clear all").performClick()
    mainClock.advanceTimeBy(400)
    onNode(removed).assertDoesNotExist()
  }

  // endregion

  private val removed = hasContentDescription("Filter removed") and
    SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite)

  private val damageAndHp = mapOf(
    PokemonFieldIds.ATTACK_DAMAGE to Range(min = 100.0),
    PokemonFieldIds.HP to Range(min = 60.0),
  )

  private fun rarities(count: Int) = mapOf(PokemonFieldIds.RARITY to Values(Rarities.take(count).toSet()))

  private fun ComposeUiTest.chip(index: Int) =
    onNodeWithContentDescription("Remove filter: Rarity: ${Rarities[index]}")

  private fun ComposeUiTest.remove(rarity: String) {
    onNodeWithContentDescription("Remove filter: Rarity: $rarity").performClick()
    waitForIdle()
  }

  private fun ComposeUiTest.press(rarity: String, key: Key) {
    onNodeWithContentDescription("Remove filter: Rarity: $rarity").requestFocus()
    onRoot().performKeyInput { pressKey(key) }
    waitForIdle()
  }

  /** @param indices into [Rarities] */
  private fun assertApplied(vararg indices: Int) =
    assertThat(state.applied.valuesOf(PokemonFieldIds.RARITY).toList().sortedBy(Rarities::indexOf))
      .containsExactly(*indices.map { Rarities[it] }.toTypedArray())

  /** What the chip of [selection] shows and what is read out. */
  private fun textOf(selection: Pair<String, FieldSelection>): Pair<AnnotatedString, AnnotatedString> {
    lateinit var texts: Pair<AnnotatedString, AnnotatedString>
    runComposeUiTest {
      val groups = filterGroups(PokemonSearchSchema, PokemonGameDefinition.filterPresentation, emptyList())
      val filter = filterOf(selection).toAppliedFilters(PokemonSearchSchema, groups, expansions).single()
      setContent { App { texts = filter.text() to filter.spokenText() } }
      waitForIdle()
    }
    return texts
  }

  private fun ComposeUiTest.setRow(selections: Map<String, FieldSelection>, fontScale: Float = 1f) {
    setContent {
      App {
        CompositionLocalProvider(LocalDensity provides Density(1f, fontScale)) { Row() }
      }
    }
    selections.forEach { (field, selection) -> state.eventSink(FilterUiEvent.Select(field, selection)) }
    waitForIdle()
  }

  @Composable
  private fun App(content: @Composable () -> Unit) =
    CompositionLocalProvider(LocalGameUis provides mapOf(Game.Pokemon to PokemonGameUi)) {
      DeckBoxTheme { GameScope(Game.Pokemon, content) }
    }

  @Composable
  private fun Row() {
    val current = FilterPresenter(mode).present(
      schema = PokemonSearchSchema,
      presentation = PokemonGameDefinition.filterPresentation,
      language = language,
      expansions = emptyList(),
      storedExpansions = expansions,
    )
    SideEffect { state = current }
    val snackbarHostState = remember { SnackbarHostState() }
    val button = remember { FocusRequester() }
    Scaffold(
      snackbarHost = { SnackbarHost(snackbarHostState) },
      modifier = Modifier.requiredSize(Width, 600.dp),
    ) { _ ->
      Column {
        Box(Modifier.size(48.dp).testTag(FIELD).focusable())
        Box(Modifier.size(48.dp).testTag(BUTTON).focusRequester(button).focusable())
        AppliedFilters(current, button, Modifier.testTag(ROW))
      }
    }
    FilterSheet(current, snackbarHostState)
  }

  private companion object {
    const val FIELD = "field"
    const val BUTTON = "button"
    const val ROW = "row"
    val Width: Dp = 400.dp

    /** In the order of the sheet. */
    val Rarities = listOf(
      "Common",
      "Double Rare",
      "Hyper Rare",
      "Illustration Rare",
      "Promo",
      "Radiant Rare",
      "Rare",
      "Rare Holo",
    )
  }
}
