package app.deckbox.ui.filter.sheet

import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import app.deckbox.backend.contract.search.PokemonFieldIds
import app.deckbox.backend.contract.search.SearchSchema
import app.deckbox.core.cards.Expansion
import app.deckbox.core.catalog.CatalogMode
import app.deckbox.games.api.FilterPresentation
import dev.zacsweers.metro.Inject
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * What direct mode cannot filter by. Scrydex compares attack damage as text, so most results would be wrong. Design
 * 0006, section 4, "Rules".
 */
private val NotInDirectMode = setOf(PokemonFieldIds.ATTACK_DAMAGE)

/**
 * Holds the selections of one filter sheet, in saved state. Design 0006, section 4.
 *
 * @param mode in direct mode the fields of [NotInDirectMode] are left out, and a selection of one is dropped
 */
@Inject
class FilterPresenter(private val mode: CatalogMode) {

  /**
   * @param language code of the language that the search runs in. When it changes, the selected expansions are cleared,
   * because another language has other expansions
   * @param expansions those of [language], or none while they load
   * @param storedExpansions those of [language] that are stored, which name an applied filter. Null while they are read
   */
  @Composable
  fun present(
    schema: SearchSchema,
    presentation: Map<String, FilterPresentation>,
    language: String,
    expansions: List<Expansion>,
    storedExpansions: List<Expansion>? = expansions,
  ): FilterUiState {
    val leftOut = if (mode == CatalogMode.Direct) NotInDirectMode else emptySet()
    val offered = remember(schema, leftOut) { schema.copy(fields = schema.fields.filterNot { it.id in leftOut }) }
    val groups = remember(offered, presentation, expansions) { filterGroups(offered, presentation, expansions) }
    val expansionFields = remember(groups) {
      groups.flatMap { it.fields }.filter { it.control is FilterControl.Expansions }.map { it.id }.toSet()
    }

    var saved by rememberSaveable(stateSaver = SavedFilter.Saver) { mutableStateOf(SavedFilter(language)) }

    fun SavedFilter.asOffered() = inLanguage(language, expansionFields).without(leftOut)

    // Applied before the state is returned, so no search runs in the new language with the old expansions, or with a
    // filter that is not offered
    val current = saved.asOffered()
    SideEffect { saved = saved.asOffered() }

    val applied = current.appliedWhileOpen ?: current.filter
    val appliedFilters = remember(offered, groups, applied, storedExpansions) {
      applied.toAppliedFilters(offered, groups, storedExpansions)
    }

    return FilterUiState(
      groups = groups,
      isOpen = current.appliedWhileOpen != null,
      filter = current.filter,
      applied = applied,
      appliedFilters = appliedFilters,
      expansionCleared = current.expansionCleared,
      canUndoClear = current.cleared != null,
    ) { event ->
      val latest = saved.asOffered()
      saved = when (event) {
        FilterUiEvent.Open -> latest.copy(appliedWhileOpen = latest.appliedWhileOpen ?: latest.filter)
        FilterUiEvent.Close -> latest.copy(appliedWhileOpen = null)
        is FilterUiEvent.Select -> latest.copy(
          filter = latest.filter.select(event.fieldId, event.selection),
          expansionCleared = latest.expansionCleared && event.fieldId !in expansionFields,
          cleared = null,
        )
        FilterUiEvent.Clear -> latest.copy(filter = SearchFilter(), expansionCleared = false, cleared = null)
        is FilterUiEvent.Remove -> latest.copy(filter = latest.filter.remove(event.filter), cleared = null)
        FilterUiEvent.ClearApplied -> latest.copy(
          filter = SearchFilter(),
          expansionCleared = false,
          cleared = latest.filter,
        )
        FilterUiEvent.UndoClear -> latest.copy(filter = latest.cleared ?: latest.filter, cleared = null)
        FilterUiEvent.UndoExpired -> latest.copy(cleared = null)
        FilterUiEvent.ExpansionNoticeShown -> latest.copy(expansionCleared = false)
      }
    }
  }
}

/**
 * @property language the one that [filter] was made in
 * @property appliedWhileOpen the filter from before the sheet was opened. Null while it is closed
 * @property cleared what [FilterUiEvent.UndoClear] puts back, or null when it is not offered
 */
@Serializable
internal data class SavedFilter(
  val language: String,
  val filter: SearchFilter = SearchFilter(),
  val expansionCleared: Boolean = false,
  val appliedWhileOpen: SearchFilter? = null,
  val cleared: SearchFilter? = null,
) {

  fun inLanguage(language: String, expansionFields: Set<String>): SavedFilter {
    if (language == this.language) return this
    val kept = filter.selections - expansionFields
    return copy(
      language = language,
      filter = SearchFilter(kept),
      expansionCleared = expansionCleared || kept.size < filter.selections.size,
      appliedWhileOpen = appliedWhileOpen?.let { SearchFilter(it.selections - expansionFields) },
      cleared = null,
    )
  }

  /** Without any selection of [fieldIds], also in what can come back. */
  fun without(fieldIds: Set<String>): SavedFilter {
    fun SearchFilter.without() = SearchFilter(selections - fieldIds)
    return copy(
      filter = filter.without(),
      appliedWhileOpen = appliedWhileOpen?.without(),
      cleared = cleared?.without()?.takeIf { it.selections.isNotEmpty() },
    )
  }

  companion object {
    /** As JSON text, which every platform can save. */
    val Saver: Saver<SavedFilter, String> = Saver(
      save = { Json.encodeToString(serializer(), it) },
      restore = { Json.decodeFromString(serializer(), it) },
    )
  }
}
