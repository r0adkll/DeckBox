package app.deckbox.ui.pricing

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import app.deckbox.core.catalog.CatalogMode
import app.deckbox.core.coroutines.LoadState
import app.deckbox.core.logging.LogPriority
import app.deckbox.core.logging.bark
import app.deckbox.core.pricing.PriceRefresh
import app.deckbox.core.pricing.Valuation
import app.deckbox.network.direct.DirectModeUsage
import app.deckbox.network.direct.ScrydexCredentialStore
import app.deckbox.network.direct.ScrydexKeyState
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
import kotlinx.coroutines.withTimeoutOrNull

/** The deck or booster pack that a [ValuePresenter] values. */
interface ValuedCards {
  fun observeValue(): Flow<Valuation>

  fun observePriceRefresh(): Flow<PriceRefresh>

  suspend fun refreshPrices(): Result<Unit>
}

/**
 * @property state what the [ValueSummary] shows
 * @property onRefresh for its refresh and its retry button
 */
@Stable
class PresentedValue(val state: ValueState, val onRefresh: () -> Unit) : CircuitUiState

/**
 * Decides when a builder refreshes its prices, and what its [ValueSummary] shows. Design 0004, sections 3 and 4 and
 * Appendix B.
 *
 * In backend mode it refreshes by itself, once each time the builder is opened. In direct mode a refresh spends the
 * user's credits, so it only does so when asked.
 */
@Inject
class ValuePresenter(
  private val catalogMode: CatalogMode,
  private val credentialStore: ScrydexCredentialStore,
  private val directModeUsage: DirectModeUsage,
) {

  @Composable
  fun present(cards: ValuedCards): PresentedValue {
    var readings by rememberRetained { mutableIntStateOf(0) }
    val value by rememberRetained(readings) { cards.observeLoadedValue() }.collectAsRetainedState(LoadState.Loading)
    // Null until it is known
    val priceRefresh by rememberRetained(readings) { cards.observeRefresh() }.collectAsRetainedState(null)
    val access = access()

    // Retained, so that coming back from another screen does not refresh again, and finishes a refresh that it left
    var request by rememberRetained { mutableStateOf(Request.None) }
    val isRunning = request == Request.Running ||
      (request == Request.None && priceRefresh == PriceRefresh.Automatic)
    if (isRunning) {
      val currentPriceRefresh by rememberUpdatedState(priceRefresh)
      LaunchedEffect(Unit) {
        request = Request.Running
        val isSuccess = cards.refresh()
        if (isSuccess) {
          // The new prices reach the screen a moment after they are stored. Until then it would look like a failure
          withTimeoutOrNull(1.seconds) { snapshotFlow { currentPriceRefresh }.first { it == PriceRefresh.None } }
        }
        request = if (isSuccess) Request.Succeeded else Request.Failed
      }
    }

    val state = remember(value, priceRefresh, access, request, isRunning) {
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
          offer = offer(access, priceRefresh),
        )
      }
    }
    return PresentedValue(state) {
      when {
        // What is stored could not be read, and a request would not help
        value == LoadState.Error -> readings++
        access == Access.Allowed && priceRefresh != PriceRefresh.None -> request = Request.Running
      }
    }
  }

  @Composable
  private fun access(): Access {
    if (catalogMode == CatalogMode.Backend) return Access.Allowed
    val key by credentialStore.observe().collectAsState()
    val usage by directModeUsage.observe().collectAsState()
    return when {
      key !is ScrydexKeyState.Saved -> Access.NoKey
      usage.isLimitReached -> Access.LimitReached
      else -> Access.Allowed
    }
  }

  /**
   * In backend mode it does not matter how the request went: it was the only one that is made without being asked, so
   * prices that are still wanted, such as those of a card added since, need a way to ask for them.
   */
  private fun hasFailed(request: Request, priceRefresh: PriceRefresh?): Boolean = when (priceRefresh) {
    null, PriceRefresh.None -> false
    PriceRefresh.Automatic -> request != Request.None
    is PriceRefresh.OnRequest -> request == Request.Failed
  }

  private fun offer(access: Access, priceRefresh: PriceRefresh?): RefreshOffer = when {
    access == Access.NoKey -> RefreshOffer.NoKey
    priceRefresh !is PriceRefresh.OnRequest -> RefreshOffer.None
    access == Access.LimitReached -> RefreshOffer.LimitReached(priceRefresh.credits)
    else -> RefreshOffer.Offered(priceRefresh.credits)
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

  /** Whether it worked. Reading the cards to refresh can fail too, and that must not end the app. */
  private suspend fun ValuedCards.refresh(): Boolean {
    val result = try {
      refreshPrices()
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Result.failure(e)
    }
    return result
      .onFailure { e -> bark(LogPriority.WARN, throwable = e) { "Could not refresh the prices" } }
      .isSuccess
  }

  /** Whether a request can be sent. Always [Allowed] in backend mode. */
  private enum class Access { Allowed, LimitReached, NoKey }

  /** The last one since the screen was opened. */
  private enum class Request { None, Running, Succeeded, Failed }
}
