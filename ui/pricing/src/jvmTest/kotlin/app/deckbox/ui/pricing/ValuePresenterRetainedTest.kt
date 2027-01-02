package app.deckbox.ui.pricing

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runComposeUiTest
import app.deckbox.common.compose.widgets.CatalogStatusPresenter
import app.deckbox.common.test.catalog.FakeCatalogConnection
import app.deckbox.common.test.time.FakeFatherTime
import app.deckbox.core.catalog.CatalogMode
import app.deckbox.core.pricing.PriceRefresh
import app.deckbox.core.pricing.Valuation
import app.deckbox.network.catalog.NoChargedFailures
import assertk.assertThat
import assertk.assertions.isEqualTo
import com.slack.circuit.retained.rememberRetainedStateHolder
import kotlin.test.Test
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

@OptIn(ExperimentalTestApi::class)
class ValuePresenterRetainedTest {

  /** As when a card is opened from the builder and closed again. */
  @Test
  fun aFailedRefreshIsNotRepeatedAfterAnotherScreen() = runComposeUiTest {
    val cards = OfflineCards()
    val catalog =
      CatalogStatusPresenter(FakeCatalogConnection(), CatalogMode.Backend, FakeFatherTime(), NoChargedFailures)
    val presenter = ValuePresenter(catalog)
    var isOpen by mutableStateOf(true)
    var state: ValueState? = null
    setContent {
      val holder = rememberRetainedStateHolder()
      if (isOpen) holder.RetainedStateProvider("builder") { state = presenter.present(cards).state }
    }
    waitForIdle()
    assertThat(state?.refresh).isEqualTo(RefreshState.Failed)

    isOpen = false
    waitForIdle()
    state = null
    isOpen = true
    waitForIdle()
    assertThat(state?.refresh).isEqualTo(RefreshState.Failed)
    assertThat(cards.refreshes).isEqualTo(1)
  }

  /** In direct mode one tap must not cost two requests. */
  @Test
  fun aRefreshThatFailedWhileAnotherScreenWasShownIsNotRepeated() = runComposeUiTest {
    val cards = OfflineCards(PriceRefresh.OnRequest(credits = 1))
    val presenter =
      ValuePresenter(
        CatalogStatusPresenter(FakeCatalogConnection(), CatalogMode.Direct, FakeFatherTime(), NoChargedFailures),
      )
    var isOpen by mutableStateOf(true)
    var value: PresentedValue? = null
    setContent {
      val holder = rememberRetainedStateHolder()
      if (isOpen) holder.RetainedStateProvider("builder") { value = presenter.present(cards) }
    }
    waitForIdle()
    val gate = CompletableDeferred<Unit>().also { cards.gate = it }
    value?.onRefresh?.invoke()
    waitForIdle()

    isOpen = false
    waitForIdle()
    gate.complete(Unit)
    waitForIdle()
    isOpen = true
    waitForIdle()

    assertThat(value?.state?.refresh).isEqualTo(RefreshState.Failed)
    assertThat(cards.refreshes).isEqualTo(1)
  }

  private class OfflineCards(private val priceRefresh: PriceRefresh = PriceRefresh.Automatic) : ValuedCards {
    var gate: CompletableDeferred<Unit>? = null
    var refreshes = 0
      private set

    override fun observeValue(): Flow<Valuation> = flowOf(
      Valuation(
        subtotals = emptyList(),
        pricedCards = 0,
        unpricedCards = 0,
        notLoadedCards = 4,
        missingCards = 0,
        stalePrices = 0,
        oldestPriceAt = null,
      ),
    )

    override fun observePriceRefresh(): Flow<PriceRefresh> = flowOf(priceRefresh)

    override suspend fun refreshPrices(): Result<Unit> {
      refreshes++
      gate?.await()
      return Result.failure(Exception("offline"))
    }
  }
}
