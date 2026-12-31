package app.deckbox.ui.filter.sheet

import androidx.compose.runtime.Stable

/**
 * The filter sheet. Design 0006, section 4.
 *
 * @property groups every field of the game, in the order drawn
 * @property isOpen whether the sheet is shown
 * @property filter the selections in the sheet
 * @property applied what to filter by. It is [filter], except that an open sheet changes nothing until it is closed, so
 * that a search does not run for every tap
 * @property expansionCleared whether to say that a change of language cleared the expansion filter
 */
@Stable
data class FilterUiState(
  val groups: List<FilterGroup>,
  val isOpen: Boolean,
  val filter: SearchFilter,
  val applied: SearchFilter,
  val expansionCleared: Boolean,
  val eventSink: (FilterUiEvent) -> Unit,
)

sealed interface FilterUiEvent {
  data object Open : FilterUiEvent

  /** The sheet was closed, by its button or in any other way. This applies the selections. */
  data object Close : FilterUiEvent

  /** Replaces the selection of a field. A null or blank one removes it. */
  data class Select(val fieldId: String, val selection: FieldSelection?) : FilterUiEvent

  /** Removes every selection. */
  data object Clear : FilterUiEvent

  /** The user was told that the expansion filter was cleared. */
  data object ExpansionNoticeShown : FilterUiEvent
}
