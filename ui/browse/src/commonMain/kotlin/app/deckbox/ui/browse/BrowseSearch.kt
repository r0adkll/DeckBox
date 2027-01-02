package app.deckbox.ui.browse

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import app.deckbox.ui.filter.sheet.SearchFilter
import kotlinx.coroutines.delay
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** How long the user has to have changed nothing. */
private const val SEARCH_PAUSE_MS = 500L

/**
 * All that the user chooses about a search.
 *
 * @property text trimmed, and null rather than blank
 */
@Serializable
internal data class BrowseSearch(
  val text: String?,
  val filter: SearchFilter,
  val language: String,
) {
  companion object {
    /** As JSON text, which every platform can save. */
    val Saver: Saver<BrowseSearch, String> = Saver(
      save = { Json.encodeToString(serializer(), it) },
      restore = { Json.decodeFromString(serializer(), it) },
    )
  }
}

/**
 * The search whose results are on the screen, which is behind what the user has chosen during a pause.
 *
 * @property search the last one started
 * @property isPending whether the user has chosen another one since
 * @property startNow starts the latest one without waiting for the end of the pause
 */
internal class StartedSearch(
  val search: BrowseSearch,
  val isPending: Boolean,
  val startNow: () -> Unit,
)

/**
 * Decides when [latest] is searched for, since in direct mode each search can cost a credit. Design 0006, section 4,
 * "Removing".
 *
 * It waits until [latest] has not changed for a while. A change of language and closing the sheet do not wait. Whatever
 * starts a search, it is always [latest] as a whole, and so nothing is left to search for afterwards.
 *
 * @param isSheetOpen nothing is searched for meanwhile, except in another language
 */
@Composable
internal fun rememberStartedSearch(latest: BrowseSearch, isSheetOpen: Boolean): StartedSearch {
  var saved by rememberSaveable(stateSaver = BrowseSearch.Saver) { mutableStateOf(latest) }
  var isDue by remember { mutableStateOf(false) }
  var wasSheetOpen by remember { mutableStateOf(isSheetOpen) }

  // Decided before the state is returned, so that no search runs in the new language with the old expansions
  val isLanguageChanged = latest.language != saved.language
  val current = if (isLanguageChanged || !isSheetOpen && (isDue || wasSheetOpen)) latest else saved
  SideEffect {
    saved = current
    isDue = false
    wasSheetOpen = isSheetOpen
  }

  val isPending = current != latest
  LaunchedEffect(latest, isPending, isSheetOpen) {
    if (isPending && !isSheetOpen) {
      delay(SEARCH_PAUSE_MS)
      isDue = true
    }
  }
  return StartedSearch(current, isPending, startNow = { isDue = true })
}
