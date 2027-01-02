package app.deckbox.ui.browse

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.paging.PagingData
import androidx.paging.compose.LazyPagingItems
import app.deckbox.common.compose.widgets.Announcement
import app.deckbox.common.compose.widgets.hasFirstPageFailed
import app.deckbox.common.compose.widgets.isFirstPageLoading
import app.deckbox.core.cards.Card
import deckbox.ui.browse.generated.resources.Res
import deckbox.ui.browse.generated.resources.browse_results
import deckbox.ui.browse.generated.resources.browse_results_none
import kotlinx.coroutines.flow.Flow
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/**
 * Tells screen readers how many cards the search found that followed the removal of filters. Nobody sees the cards
 * change there. Design 0006, section 4, "Accessibility".
 *
 * @param cards those of [state]
 * @param removals how often the user has removed filters under the search bar
 */
@Composable
internal fun ResultsAnnouncement(state: BrowseUiState, cards: LazyPagingItems<*>, removals: Int) {
  var seenRemovals by remember { mutableIntStateOf(removals) }
  // What was shown when filters were removed. The count is that of whatever takes its place
  var left by remember { mutableStateOf<Flow<PagingData<Card>>?>(null) }
  var counted by remember { mutableStateOf<Flow<PagingData<Card>>?>(null) }
  var count by remember { mutableIntStateOf(0) }
  var occurrence by remember { mutableIntStateOf(0) }

  val isLoading = cards.isFirstPageLoading
  val hasFailed = cards.hasFirstPageFailed
  val totalCount = state.catalog.totalCount
  LaunchedEffect(removals, state.isSearchPending, state.cards, isLoading, hasFailed, totalCount) {
    if (removals != seenRemovals) {
      seenRemovals = removals
      left = state.cards
    }
    if (left == null || state.isSearchPending) return@LaunchedEffect
    when {
      // They were put back in the pause, so there was no search. A failure announces itself
      left === state.cards || hasFailed -> left = null
      !isLoading && totalCount != null -> {
        left = null
        counted = state.cards
        count = totalCount
        occurrence++
      }
    }
  }

  Announcement(
    text = if (count == 0) {
      stringResource(Res.string.browse_results_none)
    } else {
      pluralStringResource(Res.plurals.browse_results, count, count)
    },
    // The number of other cards is not to be found
    occurrence = if (counted === state.cards) occurrence else 0,
  )
}
