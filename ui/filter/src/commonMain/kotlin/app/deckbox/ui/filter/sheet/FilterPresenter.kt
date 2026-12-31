package app.deckbox.ui.filter.sheet

import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import app.deckbox.backend.contract.search.SearchSchema
import app.deckbox.core.cards.Expansion
import app.deckbox.games.api.FilterPresentation
import dev.zacsweers.metro.Inject
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Holds the selections of one filter sheet, in saved state. Design 0006, section 4. */
@Inject
class FilterPresenter {

  /**
   * @param language code of the language that the search runs in. When it changes, the selected expansions are cleared,
   * because another language has other expansions
   * @param expansions those of [language], or none while they load
   */
  @Composable
  fun present(
    schema: SearchSchema,
    presentation: Map<String, FilterPresentation>,
    language: String,
    expansions: List<Expansion>,
  ): FilterUiState {
    val groups = remember(schema, presentation, expansions) { filterGroups(schema, presentation, expansions) }
    val expansionFields = remember(groups) {
      groups.flatMap { it.fields }.filter { it.control is FilterControl.Expansions }.map { it.id }.toSet()
    }

    var saved by rememberSaveable(stateSaver = SavedFilter.Saver) { mutableStateOf(SavedFilter(language)) }

    // Applied before the state is returned, so no search runs in the new language with the old expansions
    val current = saved.inLanguage(language, expansionFields)
    SideEffect { saved = saved.inLanguage(language, expansionFields) }

    return FilterUiState(
      groups = groups,
      filter = current.filter,
      expansionCleared = current.expansionCleared,
    ) { event ->
      val latest = saved.inLanguage(language, expansionFields)
      saved = when (event) {
        is FilterUiEvent.Select -> latest.copy(
          filter = latest.filter.select(event.fieldId, event.selection),
          expansionCleared = latest.expansionCleared && event.fieldId !in expansionFields,
        )
        FilterUiEvent.Clear -> SavedFilter(language)
        FilterUiEvent.ExpansionNoticeShown -> latest.copy(expansionCleared = false)
      }
    }
  }
}

/** @property language the one that [filter] was made in */
@Serializable
internal data class SavedFilter(
  val language: String,
  val filter: SearchFilter = SearchFilter(),
  val expansionCleared: Boolean = false,
) {

  fun inLanguage(language: String, expansionFields: Set<String>): SavedFilter {
    if (language == this.language) return this
    val kept = filter.selections - expansionFields
    return SavedFilter(
      language = language,
      filter = SearchFilter(kept),
      expansionCleared = expansionCleared || kept.size < filter.selections.size,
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
