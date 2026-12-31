package app.deckbox.ui.filter

import app.deckbox.common.test.fixtures.testExpansion
import app.deckbox.common.test.turbine.awaitSettledItem
import app.deckbox.core.model.Expansion
import app.deckbox.core.model.SearchFilter
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import com.slack.circuit.runtime.CircuitUiState
import com.slack.circuit.test.presenterTestOf
import kotlin.test.Test
import kotlinx.coroutines.test.runTest

class FilterPresenterTest {

  private val expansion = testExpansion("base1")

  private var expansions: () -> List<Expansion> = { listOf(expansion) }
  private var rarities: () -> List<String> = { listOf("Common") }
  private var subtypes: () -> List<String> = { listOf("Basic") }
  private val loads = mutableListOf<String>()

  private val presenter = FilterPresenter(
    specs = emptyList(),
    getExpansions = {
      loads += "expansions"
      expansions()
    },
    getRarities = {
      loads += "rarities"
      rarities()
    },
    getSubtypes = {
      loads += "subtypes"
      subtypes()
    },
  )

  @Test
  fun failedExpansionsAreEmptyAndKeepTheOtherOptions() {
    expansions = { fail() }

    testSettled("expansions-fail") { state ->
      assertThat(state.expansions).isEmpty()
      assertThat(state.rarities).containsExactly("Common")
      assertThat(state.subtypes).containsExactly("Basic")
    }
  }

  @Test
  fun failedRaritiesAreEmptyAndKeepTheOtherOptions() {
    rarities = { fail() }

    testSettled("rarities-fail") { state ->
      assertThat(state.expansions).containsExactly(expansion)
      assertThat(state.rarities).isEmpty()
      assertThat(state.subtypes).containsExactly("Basic")
    }
  }

  @Test
  fun failedSubtypesAreEmptyAndKeepTheOtherOptions() {
    subtypes = { fail() }

    testSettled("subtypes-fail") { state ->
      assertThat(state.expansions).containsExactly(expansion)
      assertThat(state.rarities).containsExactly("Common")
      assertThat(state.subtypes).isEmpty()
    }
  }

  @Test
  fun openingTheFilterLoadsOnlyTheFailedOptionsAgain() = runTest {
    rarities = { fail() }

    presenterTestOf({ State(presenter.present("retry", SearchFilter())) }) {
      val failed = awaitSettledItem(this@runTest).filter
      loads.clear()
      rarities = { listOf("Common") }

      failed.eventSink(FilterUiEvent.Opened)

      assertThat(awaitSettledItem(this@runTest).filter.rarities).containsExactly("Common")
      assertThat(loads).isEqualTo(listOf("rarities"))
      cancelAndIgnoreRemainingEvents()
    }
  }

  // Circuit only tests presenters of a CircuitUiState
  private data class State(val filter: FilterUiState) : CircuitUiState

  private fun fail(): Nothing = throw IllegalStateException("failed to load")

  // The filter registry outlives a presenter, so each test has a key of its own
  private fun testSettled(key: String, assertions: (FilterUiState) -> Unit) = runTest {
    presenterTestOf({ State(presenter.present(key, SearchFilter())) }) {
      assertions(awaitSettledItem(this@runTest).filter)
      cancelAndIgnoreRemainingEvents()
    }
  }
}
