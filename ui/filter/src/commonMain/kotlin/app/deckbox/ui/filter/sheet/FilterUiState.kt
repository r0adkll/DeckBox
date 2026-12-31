package app.deckbox.ui.filter.sheet

import androidx.compose.runtime.Stable

/**
 * The filter sheet. Design 0006, section 4.
 *
 * @property groups every field of the game, in the order drawn
 * @property expansionCleared whether to say that a change of language cleared the expansion filter
 */
@Stable
data class FilterUiState(
  val groups: List<FilterGroup>,
  val filter: SearchFilter,
  val expansionCleared: Boolean,
  val eventSink: (FilterUiEvent) -> Unit,
)

sealed interface FilterUiEvent {
  /** Replaces the selection of a field. A null or blank one removes it. */
  data class Select(val fieldId: String, val selection: FieldSelection?) : FilterUiEvent

  /** Removes every selection. */
  data object Clear : FilterUiEvent

  /** The user was told that the expansion filter was cleared. */
  data object ExpansionNoticeShown : FilterUiEvent
}
