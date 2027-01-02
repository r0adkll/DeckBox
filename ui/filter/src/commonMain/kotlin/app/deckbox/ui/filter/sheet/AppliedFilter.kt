package app.deckbox.ui.filter.sheet

import androidx.compose.runtime.Immutable
import app.deckbox.backend.contract.search.SearchSchema
import app.deckbox.core.cards.Expansion

/**
 * A filter that the user can remove by itself: one value of a field, or its range or text. Design 0006, section 4,
 * "Applied filters".
 *
 * @property labelKey as [FilterField.labelKey]
 */
@Immutable
data class AppliedFilter(
  val fieldId: String,
  val labelKey: String?,
  val value: Value,
) {

  /** What of the field's [FieldSelection.Values] this is. Empty for a range or a text. */
  internal val values: Set<String>
    get() = when (value) {
      is Value.Option -> setOf(value.name)
      is Value.OfExpansion -> setOf(value.id)
      is Value.Range, is Value.Text -> emptySet()
    }

  /** Tells it from the others of the same search, whatever is known about it. */
  internal val id: Pair<String, Set<String>> get() = fieldId to values

  @Immutable
  sealed interface Value {
    /** @property name the canonical English value, which is also its label */
    data class Option(val name: String) : Value

    /**
     * @property expansion null if it is not stored
     * @property isLookedUp whether that is known yet
     */
    data class OfExpansion(val id: String, val expansion: Expansion?, val isLookedUp: Boolean = true) : Value

    data class Range(val range: FieldSelection.Range) : Value

    /** @property text trimmed */
    data class Text(val text: String) : Value
  }
}

/**
 * The selections that give a clause, in the order of the sheet: by field, and then as the field lists its options. What
 * it does not list comes last.
 *
 * @param expansions the stored ones of the current language, or null while they are read
 */
internal fun SearchFilter.toAppliedFilters(
  schema: SearchSchema,
  groups: List<FilterGroup>,
  expansions: List<Expansion>?,
): List<AppliedFilter> {
  val searchFields = schema.fields.associateBy { it.id }
  return groups.flatMap { it.fields }.flatMap { field ->
    val selection = selections[field.id]?.takeIf { it.toClause(searchFields.getValue(field.id)) != null }
    val values = when (selection) {
      null -> emptyList()
      is FieldSelection.Range -> listOf(AppliedFilter.Value.Range(selection))
      is FieldSelection.Text -> listOf(AppliedFilter.Value.Text(selection.text.trim()))
      is FieldSelection.Values -> when (val control = field.control) {
        is FilterControl.Expansions -> selection.values.inOrderOf(expansions.orEmpty().map { it.key.id }).map { id ->
          AppliedFilter.Value.OfExpansion(id, expansions?.find { it.key.id == id }, isLookedUp = expansions != null)
        }
        else -> selection.values.inOrderOf(control.options()).map { AppliedFilter.Value.Option(it) }
      }
    }
    values.map { AppliedFilter(field.id, field.labelKey, it) }
  }
}

private fun FilterControl.options(): List<String> = when (this) {
  is FilterControl.Chips -> options
  is FilterControl.Options -> options
  is FilterControl.Symbols -> options
  is FilterControl.Expansions, is FilterControl.Range, FilterControl.Text -> emptyList()
}

private fun Set<String>.inOrderOf(options: List<String>): List<String> =
  options.filter { it in this } + (this - options.toSet()).sorted()
