package app.deckbox.ui.filter

import androidx.compose.runtime.Composable
import androidx.compose.runtime.IntState
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import app.deckbox.core.logging.bark
import app.deckbox.core.model.Expansion
import app.deckbox.core.model.Format
import app.deckbox.core.model.SearchFilter
import app.deckbox.ui.filter.spec.FilterSpec
import app.deckbox.ui.filter.state.rememberSearchFilter
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.flow.first

open class FilterPresenter(
  private val specs: List<FilterSpec>,
  private val getExpansions: suspend () -> List<Expansion>,
  private val getRarities: suspend () -> List<String>,
  private val getSubtypes: suspend () -> List<String>,
) {

  @Composable
  open fun present(
    key: String,
  ): FilterUiState {
    return present(key, SearchFilter())
  }

  @Composable
  open fun present(
    key: String,
    initialFilter: SearchFilter,
  ): FilterUiState {
    val openCount = remember { mutableIntStateOf(0) }
    val expansions by loadOptions(openCount, getExpansions)
    val rarities by loadOptions(openCount, getRarities)
    val subtypes by loadOptions(openCount, getSubtypes)

    var visibleFormat by remember { mutableStateOf(Format.STANDARD) }

    var filter by rememberSearchFilter(
      key = key,
      initial = initialFilter,
    )

    return FilterUiState(
      specs = specs,
      expansions = expansions,
      rarities = rarities,
      subtypes = subtypes,
      visibleExpansionFormat = visibleFormat,
      filter = filter,
    ) { event ->
      when (event) {
        FilterUiEvent.Opened -> openCount.intValue++
        FilterUiEvent.ClearFilter -> {
          filter = SearchFilter()
        }
        is FilterUiEvent.FilterChange -> {
          filter = event.action.applyToFilter(expansions, filter)
        }
        is FilterUiEvent.ChangeVisibleExpansions -> visibleFormat = event.format
      }
    }
  }
}

/**
 * What [load] returns, or an empty list until it succeeds. A failed load is tried again when [openCount] changes.
 */
@Composable
private fun <T> loadOptions(openCount: IntState, load: suspend () -> List<T>): State<List<T>> {
  return produceState(emptyList(), load) {
    while (true) {
      try {
        value = load()
        break
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        bark(throwable = e) { "Error loading filter options" }
      }
      val failedAt = openCount.intValue
      snapshotFlow { openCount.intValue }.first { it != failedAt }
    }
  }
}
