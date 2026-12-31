package app.deckbox.ui.filter.sheet

import androidx.compose.runtime.Immutable
import app.deckbox.backend.contract.search.FieldKind
import app.deckbox.backend.contract.search.Operator
import app.deckbox.backend.contract.search.SearchField
import app.deckbox.backend.contract.search.SearchSchema
import app.deckbox.core.cards.Expansion
import app.deckbox.games.api.ControlHint
import app.deckbox.games.api.FilterPresentation

/**
 * Fields that the sheet lists together. Design 0006, section 4.
 *
 * @property labelKey resolved by the game's `ui` module. Null for "More", which holds the fields the game does not
 * present and is always last
 */
@Immutable
data class FilterGroup(
  val labelKey: String?,
  val fields: List<FilterField>,
)

/**
 * One field of the sheet. Its selection is in [SearchFilter.selections] under [id].
 *
 * @property labelKey resolved by the game's `ui` module. Null when the game does not present the field, which then
 * has only its [id] to show
 */
@Immutable
data class FilterField(
  val id: String,
  val labelKey: String?,
  val control: FilterControl,
)

/** How a field is drawn, with what it offers. Design 0006, Appendix F. */
@Immutable
sealed interface FilterControl {

  /** A control that selects [FieldSelection.Values]. */
  sealed interface Choice : FilterControl {
    /** Whether several values can be selected. */
    val multiple: Boolean
  }

  /** @property options canonical English values, which are also their labels */
  data class Chips(val options: List<String>, override val multiple: Boolean) : Choice

  /** A searchable list. */
  data class Options(val options: List<String>, override val multiple: Boolean) : Choice

  /** A grid of the game's symbols. Each option is a token that the game's `ui` module draws. */
  data class Symbols(val options: List<String>, override val multiple: Boolean) : Choice

  /**
   * A searchable list of expansions, whose values are their ids.
   *
   * @property expansions those of the current language, in the order given
   */
  data class Expansions(val expansions: List<Expansion>, override val multiple: Boolean) : Choice

  /**
   * Selects a [FieldSelection.Range].
   *
   * @property bounds the ends of the slider, not a limit on the selection. Null when there is no slider
   */
  data class Range(val bounds: ClosedFloatingPointRange<Double>?) : FilterControl

  /** Selects a [FieldSelection.Text]. */
  data object Text : FilterControl
}

/** The most options that are drawn as chips when the game states no preference. */
private const val MAX_CHIPS = 12

/**
 * Every field of [schema] once, grouped and ordered by [presentation]. Fields with the same order keep the schema's.
 *
 * @param presentation by field id. One of a field that the schema does not have is ignored
 * @param expansions the expansions of the current language
 */
fun filterGroups(
  schema: SearchSchema,
  presentation: Map<String, FilterPresentation>,
  expansions: List<Expansion>,
): List<FilterGroup> {
  val (presented, other) = schema.fields.partition { it.id in presentation }

  val groups = presented
    .map { it to presentation.getValue(it.id) }
    .sortedBy { (_, shown) -> shown.order }
    .groupBy(
      keySelector = { (_, shown) -> shown.group },
      valueTransform = { (field, shown) ->
        FilterField(field.id, shown.labelKey, field.control(shown.control, expansions))
      },
    )
    .map { (labelKey, fields) -> FilterGroup(labelKey, fields) }
  if (other.isEmpty()) return groups

  val more = other.map { FilterField(it.id, labelKey = null, it.control(ControlHint.Auto, expansions)) }
  return groups + FilterGroup(labelKey = null, more)
}

/** The kind decides what can be selected. A [hint] that does not suit it counts as [ControlHint.Auto]. */
private fun SearchField.control(hint: ControlHint, expansions: List<Expansion>): FilterControl = when (kind) {
  FieldKind.Range -> {
    val lower = min
    val upper = max
    FilterControl.Range(if (lower != null && upper != null) lower..upper else null)
  }

  FieldKind.Text -> FilterControl.Text

  FieldKind.Choice, FieldKind.MultiChoice -> {
    val multiple = Operator.AnyOf in operators
    when (hint) {
      ControlHint.Chips -> FilterControl.Chips(options, multiple)
      ControlHint.List -> FilterControl.Options(options, multiple)
      ControlHint.Symbols -> FilterControl.Symbols(options, multiple)
      ControlHint.Expansion -> FilterControl.Expansions(expansions, multiple)
      ControlHint.Auto, ControlHint.Range, ControlHint.Text -> if (options.size <= MAX_CHIPS) {
        FilterControl.Chips(options, multiple)
      } else {
        FilterControl.Options(options, multiple)
      }
    }
  }
}
