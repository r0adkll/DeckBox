package app.deckbox.ui.filter.sheet

import androidx.compose.runtime.Immutable
import app.deckbox.backend.contract.search.Clause
import app.deckbox.backend.contract.search.Operator
import app.deckbox.backend.contract.search.SearchField
import app.deckbox.backend.contract.search.SearchSchema
import app.deckbox.core.cards.Card
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * What the user selected in the filter sheet. Design 0006, section 4 and Appendix F.
 *
 * @property selections by field id of the game's [SearchSchema]
 */
@Immutable
@Serializable
data class SearchFilter(
  val selections: Map<String, FieldSelection> = emptyMap(),
) {
  /** Replaces the selection of [fieldId]. Null, or a selection that is [blank][FieldSelection.isBlank], removes it. */
  fun select(fieldId: String, selection: FieldSelection?): SearchFilter = SearchFilter(
    if (selection == null || selection.isBlank) selections - fieldId else selections + (fieldId to selection),
  )

  /** Removes one value of a field, or its whole range or text. */
  internal fun remove(filter: AppliedFilter): SearchFilter {
    val values = (selections[filter.fieldId] as? FieldSelection.Values)?.values
    return select(filter.fieldId, values?.let { FieldSelection.Values(it - filter.values) })
  }
}

/** The selection of one field. Design 0006, Appendix A. */
@Immutable
@Serializable
sealed interface FieldSelection {

  /** Whether it selects nothing, so that it does not filter. */
  val isBlank: Boolean

  /** @property values canonical English values, or the ids of expansions */
  @Serializable
  @SerialName("values")
  data class Values(val values: Set<String>) : FieldSelection {
    override val isBlank: Boolean get() = values.isEmpty()
  }

  /**
   * Both bounds are included, and a null one is open. A slider's handle at the end of its track is an open bound.
   *
   * @throws IllegalArgumentException if a bound is not finite, since a query cannot state it
   */
  @Serializable
  @SerialName("range")
  data class Range(val min: Double? = null, val max: Double? = null) : FieldSelection {
    init {
      require(min?.isFinite() != false && max?.isFinite() != false) { "Bounds must be finite: $min to $max" }
    }

    override val isBlank: Boolean get() = min == null && max == null
  }

  /** @property text as typed. It is trimmed when the filter is applied, so that a space can be typed */
  @Serializable
  @SerialName("text")
  data class Text(val text: String) : FieldSelection {
    override val isBlank: Boolean get() = text.isBlank()
  }
}

/**
 * The filter as clauses of a query, in the order of [schema]. The same selections always give the same clauses.
 *
 * A selection that the schema cannot express, such as one of a field it does not have, gives no clause.
 */
fun SearchFilter.toClauses(schema: SearchSchema): List<Clause> =
  schema.fields.mapNotNull { field -> selections[field.id]?.toClause(field) }

/** Null if [field] cannot express it. */
internal fun FieldSelection.toClause(field: SearchField): Clause? {
  if (isBlank) return null
  return when (this) {
    is FieldSelection.Values -> when {
      Operator.AnyOf in field.operators -> Clause.AnyOf(field.id, values.sorted())
      Operator.Equals in field.operators && values.size == 1 -> Clause.Equals(field.id, values.single())
      else -> null
    }

    is FieldSelection.Range -> Clause.Range(field.id, min, max).takeIf { Operator.Range in field.operators }

    is FieldSelection.Text -> when {
      Operator.Contains in field.operators -> Clause.Contains(field.id, text.trim())
      Operator.Equals in field.operators -> Clause.Equals(field.id, text.trim())
      else -> null
    }
  }
}

/**
 * Whether a search with this filter would find [card]. It is for cards that are already loaded, such as a deck's, and
 * reads canonical values, so it treats a Japanese card as its English print.
 */
fun SearchFilter.matches(card: Card, schema: SearchSchema): Boolean = toClauses(schema).all { it.matches(card) }
