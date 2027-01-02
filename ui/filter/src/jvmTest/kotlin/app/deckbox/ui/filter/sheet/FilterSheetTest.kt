package app.deckbox.ui.filter.sheet

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.material3.Button
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import app.deckbox.backend.contract.search.PokemonFieldIds
import app.deckbox.backend.contract.search.PokemonSearchSchema
import app.deckbox.backend.contract.search.SearchSchema
import app.deckbox.common.compose.theme.DeckBoxTheme
import app.deckbox.core.catalog.CatalogMode
import app.deckbox.core.games.Game
import app.deckbox.games.api.ui.GameScope
import app.deckbox.games.api.ui.LocalGameUis
import app.deckbox.games.pokemon.impl.PokemonGameDefinition
import app.deckbox.games.pokemon.ui.PokemonGameUi
import app.deckbox.ui.filter.sheet.FieldSelection.Range
import app.deckbox.ui.filter.sheet.FieldSelection.Text as TextSelection
import app.deckbox.ui.filter.sheet.FieldSelection.Values
import assertk.assertThat
import assertk.assertions.contains
import assertk.assertions.containsExactly
import assertk.assertions.isBetween
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isGreaterThan
import assertk.assertions.isNull
import assertk.assertions.isTrue
import java.io.File
import javax.imageio.ImageIO
import kotlin.test.Test

/** The real presenter, sheet and Pokémon symbols together. Also writes what it draws to `build/renders`. */
@OptIn(ExperimentalTestApi::class)
class FilterSheetTest {

  private val english = listOf(
    expansion("sv3").copy(name = "Obsidian Flames"),
    expansion("base1").copy(name = "Base", code = "BS"),
  )
  private val japanese = listOf(
    expansion("sv3_ja", language = "ja").copy(name = "黒炎の支配者", nameEn = "Ruler of the Black Flame"),
  )

  private var mode by mutableStateOf(CatalogMode.Backend)
  private var schema = PokemonSearchSchema
  private var presentation = PokemonGameDefinition.filterPresentation
  private var language by mutableStateOf("en")
  private lateinit var state: FilterUiState

  @Test
  fun `every pokemon field is drawn and none is under More`() = runComposeUiTest {
    setSheet()

    listOf("Card", "Expansion and print", "Battle").forEach { onNode(hasText(it) and isHeading()).assertExists() }
    onNodeWithText("More").assertDoesNotExist()
    val labels = listOf(
      "Card type", "Type", "Subtype", "HP", "Evolves from", "Expansion", "Rarity", "Attack cost", "Attack damage",
      "Weakness", "Resistance", "Retreat cost",
    )
    assertThat(labels.size).isEqualTo(schema.fields.size)
    labels.forEach { onNode(hasText(it) and !hasSetTextAction()).assertExists() }
  }

  @Test
  fun `the sheet has no attack damage in direct mode`() = runComposeUiTest {
    mode = CatalogMode.Direct
    setSheet()

    onNodeWithText("Attack cost").assertExists()
    onNodeWithText("Attack damage").assertDoesNotExist()
    onNodeWithText("Weakness").performScrollTo()
    render("sheet-direct-mode", SHEET)
  }

  @Test
  fun `the sheet has attack damage in backend mode`() = runComposeUiTest {
    setSheet()

    onNodeWithText("Attack damage").assertExists()
    onNodeWithText("Weakness").performScrollTo()
    render("sheet-backend-mode", SHEET)
  }

  @Test
  fun `a field with no presentation is under More with its id`() = runComposeUiTest {
    presentation = presentation - PokemonFieldIds.SUPERTYPE
    setSheet()

    onNode(hasText("More") and isHeading()).assertExists()
    onNodeWithText("supertype").assertExists()
    onNodeWithText("Trainer").performScrollTo().performClick()

    assertSelected(PokemonFieldIds.SUPERTYPE to Values(setOf("Trainer")))
  }

  @Test
  fun `chips`() = runComposeUiTest {
    setSheet()

    onNodeWithText("Trainer").performClick()
    onNodeWithText("Energy").performClick()

    assertSelected(PokemonFieldIds.SUPERTYPE to Values(setOf("Trainer", "Energy")))
    onNodeWithText("Trainer").assertIsSelected().performClick()
    assertSelected(PokemonFieldIds.SUPERTYPE to Values(setOf("Energy")))
  }

  @Test
  fun `the symbol grid names each option once`() = runComposeUiTest {
    setSheet()
    // One each for type, weakness and resistance
    val fire = onAllNodes(hasContentDescription("Fire"))
    assertThat(fire.fetchSemanticsNodes().map { it.config[SemanticsProperties.ContentDescription] })
      .isEqualTo(List(3) { listOf("Fire") })

    fire[0].assertIsOff().performClick()
    fire[1].performScrollTo().performClick()

    assertSelected(
      PokemonFieldIds.TYPES to Values(setOf("Fire")),
      PokemonFieldIds.WEAKNESSES to Values(setOf("Fire")),
    )
    fire[0].assertIsOn()
    fire[2].assertIsOff()
  }

  @Test
  fun `a range by its number fields`() = runComposeUiTest {
    setSheet()

    numberField("HP, minimum").performTextInput("60")
    assertSelected(PokemonFieldIds.HP to Range(min = 60.0))
    onNodeWithText("60 or more").assertExists()

    // Beyond the slider
    numberField("HP, maximum").performTextInput("5x00")
    assertSelected(PokemonFieldIds.HP to Range(60.0, 500.0))
    onNodeWithText("60 to 500").assertExists()

    numberField("HP, minimum").performTextReplacement("")
    assertSelected(PokemonFieldIds.HP to Range(max = 500.0))
    onNodeWithText("500 or less").assertExists()
  }

  @Test
  fun `a range by its slider`() = runComposeUiTest {
    setSheet()
    val handles = onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.SetProgress))

    handles[0].slideTo(103f)
    assertSelected(PokemonFieldIds.HP to Range(min = 100.0))
    numberField("HP, minimum").assert("100")

    handles[1].slideTo(200f)
    assertSelected(PokemonFieldIds.HP to Range(100.0, 200.0))

    handles[0].slideTo(0f)
    handles[1].slideTo(400f)
    assertSelected()
  }

  @Test
  fun `a dragged handle follows the pointer`() = runComposeUiTest {
    setSheet()
    val slider = onAllNodes(hasContentDescription("HP") and !hasSetTextAction())[0]

    slider.performTouchInput {
      down(centerLeft + Offset(2f, 0f))
      repeat(10) { moveBy(Offset(width / 20f, 0f)) }
      up()
    }
    waitForIdle()

    val range = state.filter.selections[PokemonFieldIds.HP] as Range
    assertThat(checkNotNull(range.min)).isBetween(170.0, 220.0)
    assertThat(range.max).isNull()
  }

  @Test
  fun `a range without bounds has only its number fields`() = runComposeUiTest {
    schema = SearchSchema("pokemon", schema.fields.filter { it.id == PokemonFieldIds.HP }.map { it.copy(max = null) })
    setSheet()

    onNode(SemanticsMatcher.keyIsDefined(SemanticsActions.SetProgress)).assertDoesNotExist()
    numberField("HP, maximum").performTextInput("90")
    assertSelected(PokemonFieldIds.HP to Range(max = 90.0))
  }

  @Test
  fun `text`() = runComposeUiTest {
    setSheet()

    val field = onNode(hasContentDescription("Evolves from") and hasSetTextAction())
    field.performTextInput("Mr. ")
    field.performTextInput("Mime")

    assertSelected(PokemonFieldIds.EVOLVES_FROM to TextSelection("Mr. Mime"))
    field.assert("Mr. Mime")
  }

  @Test
  fun `a searchable list`() = runComposeUiTest {
    setSheet()

    row("Rarity").performScrollTo().performClick()
    onNode(hasSetTextAction()).performTextInput("illustration")
    onNodeWithText("Common").assertDoesNotExist()
    onNodeWithText("Illustration Rare").performClick()
    onNodeWithText("Special Illustration Rare").performClick().assertIsOn()
    onNode(hasSetTextAction()).performTextReplacement("zzz")
    onNodeWithText("No matches").assertExists()
    onNodeWithContentDescription("Back to filters").performClick()

    onNode(hasText("Rarity") and hasText("2 selected")).assertExists()
    assertSelected(PokemonFieldIds.RARITY to Values(setOf("Illustration Rare", "Special Illustration Rare")))

    row("Rarity").performClick()
    onNodeWithText("Clear").performClick()
    assertSelected()
  }

  @Test
  fun `the expansion picker finds a japanese expansion by its english name`() = runComposeUiTest {
    language = "ja"
    setSheet()

    row("Expansion").performScrollTo().performClick()
    onNode(hasSetTextAction()).performTextInput("ruler")
    val expansion = onNodeWithText("黒炎の支配者")
    assertThat(expansion.languages()).containsExactly("ja")
    expansion.performClick()

    assertSelected(PokemonFieldIds.EXPANSION to Values(setOf("sv3_ja")))
  }

  @Test
  fun `clear all removes every selection`() = runComposeUiTest {
    setSheet()
    onNodeWithText("Trainer").performClick()
    numberField("HP, minimum").performTextInput("60")

    onNodeWithText("Clear all").performClick()

    assertSelected()
    numberField("HP, minimum").assert("")
  }

  @Test
  fun `a change of language says that the expansion filter was cleared`() = runComposeUiTest {
    setScreen()
    state.eventSink(FilterUiEvent.Select(PokemonFieldIds.EXPANSION, Values(setOf("sv3"))))
    waitForIdle()

    mainClock.autoAdvance = false
    language = "ja"
    mainClock.advanceTimeBy(1_000)

    onNodeWithText("Expansion filter cleared: expansions differ by language").assertExists()
    assertThat(state.applied).isEqualTo(SearchFilter())
    mainClock.autoAdvance = true
    waitUntil(timeoutMillis = 10_000) { !state.expansionCleared }
  }

  @Test
  fun `the keyboard alone opens the sheet, sets a chip, a range and an expansion and applies them`() =
    runComposeUiTest {
      setScreen()

      tabTo(hasText("Filters"))
      press(Key.Enter)
      assertThat(state.isOpen).isTrue()

      tabTo(hasText("Trainer"))
      press(Key.Spacebar)
      tabTo(hasContentDescription("HP, minimum"))
      type("60")
      tabTo(hasText("Expansion") and hasClickAction())
      press(Key.Enter)
      tabTo(hasText("Search"))
      type("base")
      onNodeWithText("Obsidian Flames").assertDoesNotExist()
      tabTo(hasText("Base"))
      press(Key.Spacebar)
      press(Key.Escape)

      // Back at the fields, where the list was opened from
      assertThat(state.isOpen).isTrue()
      row("Expansion").assertIsFocused()
      assertThat(state.applied).isEqualTo(SearchFilter())

      tabTo(hasText("Show results"))
      press(Key.Enter)
      waitForIdle()

      assertThat(state.isOpen).isFalse()
      assertThat(state.applied).isEqualTo(
        filterOf(
          PokemonFieldIds.SUPERTYPE to Values(setOf("Trainer")),
          PokemonFieldIds.HP to Range(min = 60.0),
          PokemonFieldIds.EXPANSION to Values(setOf("base1")),
        ),
      )
    }

  @Test
  fun `escape closes the sheet and applies the selections`() = runComposeUiTest {
    setScreen()
    state.eventSink(FilterUiEvent.Open)
    waitForIdle()
    tabTo(hasText("Trainer"))
    press(Key.Spacebar)
    press(Key.Escape)
    waitForIdle()

    assertThat(state.isOpen).isFalse()
    assertThat(state.applied).isEqualTo(filterOf(PokemonFieldIds.SUPERTYPE to Values(setOf("Trainer"))))
  }

  @Test
  fun `the fields render in light and dark at normal and double font size`() = everyLook { name, isDark, fontScale ->
    // Taller than a phone, to show every field
    val height = if (fontScale == 1f) 1900 else 2700
    runDesktopComposeUiTest(PHONE_WIDTH, height) {
      setSheet(isDark, fontScale, DpSize(PHONE_WIDTH.dp, height.dp))
      selectSome()

      // Chips wrap instead of leaving the sheet
      listOf("Pokémon", "Trainer", "Energy").forEach { chip ->
        val bounds = onNode(hasText(chip) and hasClickAction()).fetchSemanticsNode().boundsInRoot
        assertThat(bounds.right, "right edge of $chip in $name").isBetween(1f, PHONE_WIDTH.toFloat())
        assertThat(bounds.width, "width of $chip in $name").isGreaterThan(20f)
      }
      render("fields-$name", SHEET)
    }
  }

  @Test
  fun `the sheet renders on a phone in light and dark at normal and double font size`() =
    everyLook { name, isDark, fontScale ->
      runDesktopComposeUiTest(PHONE_WIDTH, PHONE_HEIGHT) {
        setScreen(isDark, fontScale)
        selectSome()
        state.eventSink(FilterUiEvent.Open)
        waitForIdle()
        render("sheet-$name", MODAL)

        row("Rarity").performScrollTo().performClick()
        waitForIdle()
        render("list-$name", MODAL)
      }
    }

  private fun everyLook(block: (name: String, isDark: Boolean, fontScale: Float) -> Unit) {
    listOf("light" to false, "dark" to true).forEach { (theme, isDark) ->
      listOf(1f, 2f).forEach { block("$theme-${it.toInt()}x", isDark, it) }
    }
  }

  private fun ComposeUiTest.selectSome() {
    listOf(
      PokemonFieldIds.SUPERTYPE to Values(setOf("Pokémon")),
      PokemonFieldIds.TYPES to Values(setOf("Fire", "Water")),
      PokemonFieldIds.HP to Range(60.0, 340.0),
      PokemonFieldIds.RARITY to Values(setOf("Amazing Rare", "Common")),
    ).forEach { (field, selection) -> state.eventSink(FilterUiEvent.Select(field, selection)) }
    waitForIdle()
  }

  private fun ComposeUiTest.assertSelected(vararg selections: Pair<String, FieldSelection>) {
    waitForIdle()
    assertThat(state.filter).isEqualTo(filterOf(*selections))
  }

  private fun ComposeUiTest.numberField(description: String) =
    onNode(hasContentDescription(description) and hasSetTextAction())

  private fun ComposeUiTest.row(label: String) = onNode(hasText(label) and hasClickAction() and !hasSetTextAction())

  private fun SemanticsNodeInteraction.assert(text: String) =
    assertThat(fetchSemanticsNode().config[SemanticsProperties.EditableText].text).isEqualTo(text)

  private fun SemanticsNodeInteraction.languages(): List<String> =
    fetchSemanticsNode().config.getOrNull(SemanticsProperties.Text).orEmpty()
      .flatMap { it.spanStyles }
      .flatMap { span -> span.item.localeList?.map { it.language }.orEmpty() }

  private fun SemanticsNodeInteraction.slideTo(value: Float) =
    performSemanticsAction(SemanticsActions.SetProgress) { val _ = it(value) }

  /** Sends [key] to what has the focus. An open sheet is a window of its own, above the screen's. */
  private fun ComposeUiTest.press(key: Key) {
    onAllNodes(isFocused()).onLast().performKeyInput { pressKey(key) }
    waitForIdle()
  }

  /** Test key events carry no characters, so text goes to the field that has the focus. */
  private fun ComposeUiTest.type(text: String) {
    onAllNodes(isFocused()).onLast().performTextInput(text)
    waitForIdle()
  }

  private fun ComposeUiTest.tabTo(target: SemanticsMatcher) {
    repeat(MAX_TABS) {
      if (onAllNodes(target and isFocused()).fetchSemanticsNodes().isNotEmpty()) return
      // Nothing has the focus in a window that was just shown
      val hasFocus = onAllNodes(isFocused()).fetchSemanticsNodes().isNotEmpty()
      if (hasFocus) press(Key.Tab) else onAllNodes(isRoot()).onLast().performKeyInput { pressKey(Key.Tab) }
    }
    throw AssertionError("Tab does not reach ${target.description}")
  }

  private fun ComposeUiTest.render(name: String, tag: String) {
    val image = onNodeWithTag(tag).captureToImage().toAwtImage()
    val colors = image.getRGB(0, 0, image.width, image.height, null, 0, image.width).distinct()
    assertThat(colors.size, "colours in $name").isGreaterThan(20)
    ImageIO.write(image, "png", File("build/renders/$name.png").apply { parentFile.mkdirs() })
  }

  /** The content of the sheet, without the window it is shown in. */
  private fun ComposeUiTest.setSheet(
    isDark: Boolean = false,
    fontScale: Float = 1f,
    size: DpSize = DpSize(PHONE_WIDTH.dp, 740.dp),
  ) = setContent {
    Pokemon(isDark, fontScale) { state ->
      Surface(Modifier.requiredSize(size).testTag(SHEET)) { FilterSheetContent(state, onShowResults = {}) }
    }
  }

  /** A screen that opens the sheet from a button. */
  private fun ComposeUiTest.setScreen(isDark: Boolean = false, fontScale: Float = 1f) = setContent {
    Pokemon(isDark, fontScale) { state ->
      val snackbarHostState = remember { SnackbarHostState() }
      Scaffold(snackbarHost = { SnackbarHost(snackbarHostState) }) {
        Box { Button(onClick = { state.eventSink(FilterUiEvent.Open) }) { Text("Filters") } }
      }
      FilterSheet(state, snackbarHostState, Modifier.testTag(MODAL))
    }
  }

  @Composable
  private fun Pokemon(isDark: Boolean = false, fontScale: Float = 1f, content: @Composable (FilterUiState) -> Unit) {
    val current = FilterPresenter(mode).present(
      schema,
      presentation,
      language,
      if (language == "ja") japanese else english,
    )
    SideEffect { state = current }
    CompositionLocalProvider(
      LocalGameUis provides mapOf(Game.Pokemon to PokemonGameUi),
      LocalDensity provides Density(1f, fontScale),
    ) {
      DeckBoxTheme(useDarkColors = isDark) { GameScope(Game.Pokemon) { content(current) } }
    }
  }

  private companion object {
    const val SHEET = "sheet"
    const val MODAL = "modal"
    const val MAX_TABS = 80
    const val PHONE_WIDTH = 400
    const val PHONE_HEIGHT = 800
  }
}
