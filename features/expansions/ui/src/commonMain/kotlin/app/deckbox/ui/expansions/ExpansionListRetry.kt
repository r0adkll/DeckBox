package app.deckbox.ui.expansions

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import app.deckbox.common.compose.widgets.CatalogStatus
import app.deckbox.common.compose.widgets.RetryOption
import app.deckbox.common.compose.widgets.retryAfter
import app.deckbox.core.cards.Expansion
import app.deckbox.core.catalog.Stored
import app.deckbox.core.games.Game
import app.deckbox.core.logging.LogPriority
import app.deckbox.core.logging.bark
import app.deckbox.expansions.catalog.CatalogExpansionRepository
import app.deckbox.network.direct.CreditCosts
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOf

/**
 * What loading again after [failure] comes to where that fetches the whole list of expansions, as it does for a single
 * one in direct mode. Its cost follows from the list that is stored. It makes no request.
 */
@Composable
internal fun CatalogExpansionRepository.listRetryAfter(
  failure: Throwable?,
  status: CatalogStatus,
  game: Game,
  language: String,
): RetryOption {
  val isNeeded = failure != null && status.spendsCredits
  val stored by remember(isNeeded, game, language) {
    if (isNeeded) {
      observeStoredExpansions(game, language).catch { e ->
        bark(LogPriority.WARN, throwable = e) { "Could not read how long the list of expansions is" }
        emit(null)
      }
    } else {
      flowOf<Stored<List<Expansion>>?>(null)
    }
  }.collectAsState(null)
  val cost = stored?.let { RetryOption.Costs(CreditCosts.expansionList(it.value.size), RetryOption.Precision.About) }
    ?: RetryOption.Costs(CreditCosts.EXPANSION_LIST_PAGE, RetryOption.Precision.AtLeast)
  return status.retryAfter(failure, cost)
}
