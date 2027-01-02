package app.deckbox.ui.filter.sheet

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.LocalSaveableStateRegistry
import androidx.compose.runtime.saveable.SaveableStateRegistry
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withCompositionLocal
import app.deckbox.backend.contract.search.PokemonFieldIds
import app.deckbox.backend.contract.search.PokemonSearchSchema
import app.deckbox.common.test.turbine.awaitSettledItem
import app.deckbox.core.cards.Expansion
import app.deckbox.core.catalog.CatalogMode
import app.deckbox.games.pokemon.impl.PokemonGameDefinition
import app.deckbox.ui.filter.sheet.FieldSelection.Range
import app.deckbox.ui.filter.sheet.FieldSelection.Text
import app.deckbox.ui.filter.sheet.FieldSelection.Values
import assertk.assertThat
import assertk.assertions.contains
import assertk.assertions.containsExactly
import assertk.assertions.doesNotContain
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isTrue
import com.slack.circuit.runtime.CircuitUiState
import com.slack.circuit.test.presenterTestOf
import kotlin.test.Test
import kotlinx.coroutines.test.runTest

class FilterPresenterTest {

  private val english = listOf(expansion("sv3"))
  private val japanese = listOf(expansion("sv3_ja", language = "ja"))

  private val everyKind = mapOf(
    PokemonFieldIds.TYPES to Values(setOf("Fire", "Water")),
    PokemonFieldIds.HP to Range(min = 60.0),
    PokemonFieldIds.EVOLVES_FROM to Text("char "),
  )
  private val expansionFilter = PokemonFieldIds.EXPANSION to Values(setOf("sv3"))

  // One value, so that both change in one recomposition
  private var scope by mutableStateOf(LanguageScope("en", english))

  @Test
  fun startsWithEveryFieldAndNoSelection() = testPresenter {
    val state = settled()

    assertThat(state.groups)
      .isEqualTo(filterGroups(PokemonSearchSchema, PokemonGameDefinition.filterPresentation, english))
    assertThat(state.filter).isEqualTo(SearchFilter())
    assertThat(state.expansionCleared).isFalse()
  }

  @Test
  fun selectionsAddUpAndClearRemovesThem() = testPresenter {
    // Through one state, as two events of one frame are
    val first = settled()
    everyKind.forEach { (field, selection) -> first.eventSink(FilterUiEvent.Select(field, selection)) }

    val selected = settled()
    assertThat(selected.filter).isEqualTo(SearchFilter(everyKind))

    selected.eventSink(FilterUiEvent.Select(PokemonFieldIds.HP, Range()))
    val withoutHp = settled()
    assertThat(withoutHp.filter).isEqualTo(SearchFilter(everyKind - PokemonFieldIds.HP))

    withoutHp.eventSink(FilterUiEvent.Clear)
    assertThat(settled().filter).isEqualTo(SearchFilter())
  }

  @Test
  fun everySelectionKindSurvivesSavedState() {
    val first = SaveableStateRegistry(restoredValues = null) { true }
    testPresenter(first) {
      val state = settled()
      (everyKind + expansionFilter).forEach { (field, selection) ->
        state.eventSink(FilterUiEvent.Select(field, selection))
      }
      settled()
      saved = first.performSave()
    }

    testPresenter(SaveableStateRegistry(saved) { true }) {
      assertThat(settled().filter).isEqualTo(SearchFilter(everyKind + expansionFilter))
    }
  }

  @Test
  fun aLanguageChangedWhileTheScreenWasSavedStillClearsTheExpansion() {
    val first = SaveableStateRegistry(restoredValues = null) { true }
    testPresenter(first) {
      val state = settled()
      state.eventSink(FilterUiEvent.Select(expansionFilter.first, expansionFilter.second))
      settled()
      saved = first.performSave()
    }

    switchToJapanese()
    testPresenter(SaveableStateRegistry(saved) { true }) {
      val state = settled()
      assertThat(state.filter).isEqualTo(SearchFilter())
      assertThat(state.expansionCleared).isTrue()
    }
  }

  @Test
  fun aLanguageChangeClearsOnlyTheExpansionAndSaysSo() = testPresenter {
    val state = settled()
    (everyKind + expansionFilter).forEach { (field, selection) ->
      state.eventSink(FilterUiEvent.Select(field, selection))
    }
    assertThat(settled().expansionCleared).isFalse()

    switchToJapanese()

    // No state in the new language has the old expansion
    val changed = awaitItem()
    assertThat(changed.filter).isEqualTo(SearchFilter(everyKind))
    assertThat(changed.expansionCleared).isTrue()
    assertThat(changed.groups.flatMap { it.fields }.single { it.id == PokemonFieldIds.EXPANSION }.control)
      .isEqualTo(FilterControl.Expansions(japanese, multiple = true))
  }

  @Test
  fun aClearedExpansionDoesNotComeBackWithItsLanguage() = testPresenter {
    settled().eventSink(FilterUiEvent.Select(expansionFilter.first, expansionFilter.second))
    settled()
    switchToJapanese()
    settled()

    scope = LanguageScope("en", english)

    val state = settled()
    assertThat(state.filter).isEqualTo(SearchFilter())
    assertThat(state.expansionCleared).isTrue()
  }

  @Test
  fun aLanguageChangeWithNoExpansionSaysNothing() = testPresenter {
    settled().eventSink(FilterUiEvent.Select(PokemonFieldIds.HP, Range(min = 60.0)))
    settled()

    switchToJapanese()

    val state = settled()
    assertThat(state.filter).isEqualTo(filterOf(PokemonFieldIds.HP to Range(min = 60.0)))
    assertThat(state.expansionCleared).isFalse()
  }

  @Test
  fun theNoticeGoesWhenShownOrWhenAnotherExpansionIsSelected() {
    val other = FilterUiEvent.Select(PokemonFieldIds.EXPANSION, Values(setOf("sv3_ja")))
    listOf(FilterUiEvent.ExpansionNoticeShown, other, FilterUiEvent.Clear).forEach { event ->
      scope = LanguageScope("en", english)
      testPresenter {
        settled().eventSink(FilterUiEvent.Select(expansionFilter.first, expansionFilter.second))
        settled()
        switchToJapanese()
        val changed = settled()
        assertThat(changed.expansionCleared).isTrue()

        changed.eventSink(FilterUiEvent.Select(PokemonFieldIds.HP, Range(min = 60.0)))
        val withHp = settled()
        assertThat(withHp.expansionCleared).isTrue()

        withHp.eventSink(event)
        assertThat(settled().expansionCleared).isFalse()
      }
    }
  }

  @Test
  fun anOpenSheetAppliesNothingUntilItIsClosed() = testPresenter {
    val hp = filterOf(PokemonFieldIds.HP to Range(min = 60.0))
    val closed = settled()
    assertThat(closed.isOpen).isFalse()
    closed.eventSink(FilterUiEvent.Open)
    settled().eventSink(FilterUiEvent.Select(PokemonFieldIds.HP, Range(min = 60.0)))

    val open = settled()
    assertThat(open.isOpen).isTrue()
    assertThat(open.filter).isEqualTo(hp)
    assertThat(open.applied).isEqualTo(SearchFilter())

    open.eventSink(FilterUiEvent.Close)
    val applied = settled()
    assertThat(applied.isOpen).isFalse()
    assertThat(applied.applied).isEqualTo(hp)

    applied.eventSink(FilterUiEvent.Open)
    settled().eventSink(FilterUiEvent.Clear)
    val cleared = settled()
    assertThat(cleared.isOpen).isTrue()
    assertThat(cleared.filter).isEqualTo(SearchFilter())
    assertThat(cleared.applied).isEqualTo(hp)
  }

  @Test
  fun aLanguageChangeAlsoClearsTheAppliedExpansionOfAnOpenSheet() = testPresenter {
    val state = settled()
    (everyKind + expansionFilter).forEach { (field, selection) ->
      state.eventSink(FilterUiEvent.Select(field, selection))
    }
    state.eventSink(FilterUiEvent.Open)
    settled()

    switchToJapanese()

    val changed = awaitItem()
    assertThat(changed.isOpen).isTrue()
    assertThat(changed.applied).isEqualTo(SearchFilter(everyKind))
  }

  // region Applied filters

  /** Each of them was made from the same state, as two taps of one frame are. */
  @Test
  fun quickRemovalsAllCount() = testPresenter {
    val state = selected(everyKind)
    state.appliedFilters.dropLast(1).forEach { state.eventSink(FilterUiEvent.Remove(it)) }

    val removed = settled()
    assertThat(removed.applied).isEqualTo(SearchFilter(everyKind.filterKeys { it == PokemonFieldIds.EVOLVES_FROM }))
    assertThat(removed.appliedFilters).isEqualTo(state.appliedFilters.takeLast(1))
    assertThat(removed.canUndoClear).isFalse()
  }

  @Test
  fun clearedFiltersCanBePutBack() = testPresenter {
    selected(everyKind + expansionFilter).eventSink(FilterUiEvent.ClearApplied)
    val cleared = settled()
    assertThat(cleared.applied).isEqualTo(SearchFilter())
    assertThat(cleared.canUndoClear).isTrue()

    cleared.eventSink(FilterUiEvent.UndoClear)
    val restored = settled()
    assertThat(restored.applied).isEqualTo(SearchFilter(everyKind + expansionFilter))
    assertThat(restored.canUndoClear).isFalse()
  }

  @Test
  fun anyOtherChangeEndsTheOfferToPutThemBack() {
    val changes: List<(FilterUiState) -> Unit> = listOf(
      { it.eventSink(FilterUiEvent.Select(PokemonFieldIds.HP, Range(min = 60.0))) },
      { it.eventSink(FilterUiEvent.Clear) },
      { it.eventSink(FilterUiEvent.UndoExpired) },
      { switchToJapanese() },
    )
    changes.forEach { change ->
      scope = LanguageScope("en", english)
      testPresenter {
        selected(everyKind).eventSink(FilterUiEvent.ClearApplied)
        val cleared = settled()
        change(cleared)
        val changed = settled()
        assertThat(changed.canUndoClear).isFalse()

        // Too late, such as from a snackbar that is on its way out
        val before = changed.applied
        changed.eventSink(FilterUiEvent.UndoClear)
        changed.eventSink(FilterUiEvent.Open)
        assertThat(settled().applied).isEqualTo(before)
      }
    }
  }

  @Test
  fun clearAllInTheSheetCannotBeUndone() = testPresenter {
    val state = selected(everyKind)
    state.eventSink(FilterUiEvent.Open)
    settled().eventSink(FilterUiEvent.Clear)

    assertThat(settled().canUndoClear).isFalse()
  }

  // endregion

  // region Direct mode

  @Test
  fun inDirectModeThereIsNoAttackDamage() {
    mode = CatalogMode.Direct
    testPresenter {
      val fields = settled().fieldIds()
      assertThat(fields).doesNotContain(PokemonFieldIds.ATTACK_DAMAGE)
      assertThat(fields.size).isEqualTo(PokemonSearchSchema.fields.size - 1)
    }
  }

  @Test
  fun inBackendModeThereIsAttackDamage() = testPresenter {
    assertThat(settled().fieldIds()).contains(PokemonFieldIds.ATTACK_DAMAGE)
  }

  @Test
  fun inDirectModeAnAppliedAttackDamageFilterIsDropped() = testPresenter {
    val applied = selected(mapOf(damage, hp))
    assertThat(applied.applied).isEqualTo(filterOf(damage, hp))

    mode = CatalogMode.Direct
    val direct = settled()
    assertThat(direct.filter).isEqualTo(filterOf(hp))
    assertThat(direct.applied).isEqualTo(filterOf(hp))
    assertThat(direct.appliedFilters.map { it.fieldId }).containsExactly(PokemonFieldIds.HP)

    // Dropped, and not only hidden
    mode = CatalogMode.Backend
    assertThat(settled().applied).isEqualTo(filterOf(hp))
  }

  @Test
  fun inDirectModeNeitherAnOpenSheetNorUndoBringsAttackDamageBack() = testPresenter {
    selected(mapOf(damage)).eventSink(FilterUiEvent.ClearApplied)
    settled().eventSink(FilterUiEvent.Open)
    settled()

    mode = CatalogMode.Direct
    val direct = settled()
    assertThat(direct.applied).isEqualTo(SearchFilter())

    direct.eventSink(FilterUiEvent.UndoClear)
    direct.eventSink(FilterUiEvent.Close)
    assertThat(settled().applied).isEqualTo(SearchFilter())
  }

  // endregion

  private val damage = PokemonFieldIds.ATTACK_DAMAGE to Range(min = 100.0)
  private val hp = PokemonFieldIds.HP to Range(min = 60.0)

  private fun FilterUiState.fieldIds() = groups.flatMap { it.fields }.map { it.id }

  private suspend fun Settling.selected(selections: Map<String, FieldSelection>): FilterUiState {
    val state = settled()
    selections.forEach { (field, selection) -> state.eventSink(FilterUiEvent.Select(field, selection)) }
    return settled()
  }

  private var saved: Map<String, List<Any?>>? = null

  private var mode by mutableStateOf(CatalogMode.Backend)

  private fun switchToJapanese() {
    scope = LanguageScope("ja", japanese)
  }

  private data class LanguageScope(val language: String, val expansions: List<Expansion>)

  // Circuit only tests presenters of a CircuitUiState
  private data class State(val filter: FilterUiState) : CircuitUiState

  private interface Settling {
    suspend fun awaitItem(): FilterUiState
    suspend fun settled(): FilterUiState
  }

  private fun testPresenter(
    registry: SaveableStateRegistry = SaveableStateRegistry(restoredValues = null) { true },
    block: suspend Settling.() -> Unit,
  ) = runTest {
    presenterTestOf({ present(registry) }) {
      val turbine = this
      val settling = object : Settling {
        override suspend fun awaitItem() = turbine.awaitItem().filter
        override suspend fun settled() = turbine.awaitSettledItem(this@runTest).filter
      }
      settling.block()
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Composable
  private fun present(registry: SaveableStateRegistry): State = withCompositionLocal(
    LocalSaveableStateRegistry provides registry,
  ) {
    State(
      FilterPresenter(mode).present(
        schema = PokemonSearchSchema,
        presentation = PokemonGameDefinition.filterPresentation,
        language = scope.language,
        expansions = scope.expansions,
      ),
    )
  }
}
