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
 * @property appliedFilters [applied] as what the user can remove, in the order drawn. Empty when nothing is filtered
 * @property expansionCleared whether to say that a change of language cleared the expansion filter
 * @property canUndoClear whether to offer to put back what [FilterUiEvent.ClearApplied] removed
 */
@Stable
data class FilterUiState(
  val groups: List<FilterGroup>,
  val isOpen: Boolean,
  val filter: SearchFilter,
  val applied: SearchFilter,
  val appliedFilters: List<AppliedFilter>,
  val expansionCleared: Boolean,
  val canUndoClear: Boolean,
  val eventSink: (FilterUiEvent) -> Unit,
)

sealed interface FilterUiEvent {
  data object Open : FilterUiEvent

  /** The sheet was closed, by its button or in any other way. This applies the selections. */
  data object Close : FilterUiEvent

  /** Replaces the selection of a field. A null or blank one removes it. */
  data class Select(val fieldId: String, val selection: FieldSelection?) : FilterUiEvent

  /** Removes every selection, in the sheet. */
  data object Clear : FilterUiEvent

  /** Removes one filter without the sheet. */
  data class Remove(val filter: AppliedFilter) : FilterUiEvent

  /** Removes every filter without the sheet. [UndoClear] can put them back until something else changes. */
  data object ClearApplied : FilterUiEvent

  data object UndoClear : FilterUiEvent

  /** The offer to undo [ClearApplied] is over. */
  data object UndoExpired : FilterUiEvent

  /** The user was told that the expansion filter was cleared. */
  data object ExpansionNoticeShown : FilterUiEvent
}
