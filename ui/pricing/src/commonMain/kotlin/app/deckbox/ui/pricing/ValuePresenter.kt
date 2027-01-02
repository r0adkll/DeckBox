package app.deckbox.ui.pricing

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import app.deckbox.common.compose.rememberRetainedCoroutineScope
import app.deckbox.common.compose.widgets.CatalogStatus
import app.deckbox.common.compose.widgets.CatalogStatusPresenter
import app.deckbox.core.catalog.askedByUser
import app.deckbox.core.coroutines.LoadState
import app.deckbox.core.logging.LogPriority
import app.deckbox.core.logging.bark
import app.deckbox.core.pricing.PriceRefresh
import app.deckbox.core.pricing.Valuation
import com.slack.circuit.retained.collectAsRetainedState
import com.slack.circuit.retained.rememberRetained
import com.slack.circuit.runtime.CircuitUiState
import dev.zacsweers.metro.Inject
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** The deck or booster pack that a [ValuePresenter] values. */
interface ValuedCards {
  fun observeValue(): Flow<Valuation>

  fun observePriceRefresh(): Flow<PriceRefresh>

  suspend fun refreshPrices(): Result<Unit>
}

/**
 * @property state what the [ValueSummary] shows
 * @property catalog why nothing can be fetched, for where the [ValueSummary] leaves its place to a notice
 * @property onRefresh for its refresh and its retry button
 */
@Stable
class PresentedValue(
  val state: ValueState,
  val catalog: CatalogStatus,
  val onRefresh: () -> Unit,
) : CircuitUiState

/**
 * Decides when a builder refreshes its prices, and what its [ValueSummary] shows. Design 0004, sections 3 and 4 and
 * Appendix B.
 *
 * In backend mode it refreshes by itself, once each time the builder is opened. In direct mode a refresh spends the
 * user's credits, so it only does so when asked. While the catalog cannot be asked it does neither.
 */
@Inject
class ValuePresenter(
  private val catalogStatusPresenter: CatalogStatusPresenter,
) {

  @Composable
  fun present(cards: ValuedCards): PresentedValue {
    var readings by rememberRetained { mutableIntStateOf(0) }
    val value by rememberRetained(readings) { cards.observeLoadedValue() }.collectAsRetainedState(LoadState.Loading)
    // Null until it is known
    val priceRefresh by rememberRetained(readings) { cards.observeRefresh() }.collectAsRetainedState(null)
    val catalog = catalogStatusPresenter.present()

    // Retained with its scope, so that a refresh goes on while another screen is shown and is never sent twice
    val scope = rememberRetainedCoroutineScope()
    var request by rememberRetained { mutableStateOf<Request>(Request.None) }
    val currentPriceRefresh by rememberUpdatedState(priceRefresh)
    fun refresh(isByUser: Boolean) {
      if (request == Request.Running) return
      (request as? Request.Failed)?.let { catalog.forget(it.failure) }
      request = Request.Running
      scope.launch {
        val failure = (if (isByUser) askedByUser { cards.refresh() } else cards.refresh()).exceptionOrNull()
        if (failure == null) {
          // The new prices reach the screen a moment after they are stored. Until then it would look like a failure
          withTimeoutOrNull(1.seconds) { snapshotFlow { currentPriceRefresh }.first { it == PriceRefresh.None } }
        }
        request = if (failure == null) Request.Succeeded else Request.Failed(failure)
      }
    }
    val startsByItself =
      request == Request.None && priceRefresh == PriceRefresh.Automatic && catalog.blocked == null
    if (startsByItself) LaunchedEffect(Unit) { refresh(isByUser = false) }
    val isRunning = request == Request.Running || startsByItself

    val state = remember(value, priceRefresh, catalog, request, isRunning) {
      when (val value = value) {
        LoadState.Loading -> ValueState(valuation = null)
        LoadState.Error -> ValueState(valuation = null, RefreshState.Failed)
        is LoadState.Loaded -> ValueState(
          valuation = value.data,
          refresh = when {
            isRunning -> RefreshState.Running
            hasFailed(request, priceRefresh) -> RefreshState.Failed
            else -> RefreshState.Idle
          },
          offer = catalog.refreshOffer((priceRefresh as? PriceRefresh.OnRequest)?.credits),
        )
      }
    }
    return PresentedValue(state, catalog) {
      when {
        // What is stored could not be read, and a request would not help
        value == LoadState.Error -> readings++
        catalog.blocked == null && priceRefresh != PriceRefresh.None -> refresh(isByUser = true)
      }
    }
  }

  /**
   * In backend mode it does not matter how the request went: it was the only one that is made without being asked, so
   * prices that are still wanted, such as those of a card added since, need a way to ask for them.
   */
  private fun hasFailed(request: Request, priceRefresh: PriceRefresh?): Boolean = when (priceRefresh) {
    null, PriceRefresh.None -> false
    PriceRefresh.Automatic -> request != Request.None
    is PriceRefresh.OnRequest -> request is Request.Failed
  }

  private fun ValuedCards.observeLoadedValue(): Flow<LoadState<out Valuation>> = observeValue()
    .map<Valuation, LoadState<out Valuation>> { LoadState.Loaded(it) }
    .catch { e ->
      bark(LogPriority.ERROR, throwable = e) { "Could not value the cards" }
      emit(LoadState.Error)
    }

  private fun ValuedCards.observeRefresh(): Flow<PriceRefresh> = observePriceRefresh().catch { e ->
    bark(LogPriority.ERROR, throwable = e) { "Could not tell whether the prices are old" }
    emit(PriceRefresh.None)
  }

  /** Reading the cards to refresh can fail too, and that must not end the app. */
  private suspend fun ValuedCards.refresh(): Result<Unit> {
    val result = try {
      refreshPrices()
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Result.failure(e)
    }
    return result.onFailure { e -> bark(LogPriority.WARN, throwable = e) { "Could not refresh the prices" } }
  }

  /** The last one since the screen was opened. */
  private sealed interface Request {
    data object None : Request
    data object Running : Request
    data object Succeeded : Request
    class Failed(val failure: Throwable) : Request
  }
}
