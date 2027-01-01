package app.deckbox.features.cards.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import app.deckbox.common.compose.widgets.CatalogNotice
import app.deckbox.common.compose.widgets.CatalogStatus
import app.deckbox.common.compose.widgets.CatalogStatusPresenter
import app.deckbox.core.cards.Card
import app.deckbox.core.cards.CardAttributes
import app.deckbox.core.cards.CardKey
import app.deckbox.core.catalog.CatalogMode
import app.deckbox.core.coroutines.LoadState
import app.deckbox.core.logging.LogPriority
import app.deckbox.core.logging.bark
import app.deckbox.core.pricing.PriceRefresh
import app.deckbox.core.time.FatherTime
import app.deckbox.core.time.nowInstant
import app.deckbox.features.cards.api.catalog.CatalogCardRepository
import app.deckbox.features.cards.api.catalog.StoredCard
import app.deckbox.network.direct.CreditCosts
import app.deckbox.ui.pricing.PriceCardState
import app.deckbox.ui.pricing.RefreshOffer
import com.slack.circuit.retained.collectAsRetainedState
import com.slack.circuit.retained.rememberRetained
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.flow.catch

/**
 * What the app has of a card, before anything is fetched.
 *
 * @property snapshot the user's own copy, which has no prices. Null for a card that the user does not have
 * @property stored from the catalog. Null when it is not there, or the catalog cannot be read
 */
internal data class KnownCard(val snapshot: Card?, val stored: StoredCard?) {
  val card: Card?
    get() = stored?.card?.takeUnless { it.attributes == CardAttributes.Unreadable } ?: snapshot ?: stored?.card
}

/**
 * @property state what the price card shows
 * @property catalog why nothing can be fetched
 * @property isFetching whether the card and its prices are on their way, or it is not known yet whether they have to be
 */
internal class CardPrices(
  val state: PriceCardState,
  val catalog: CatalogStatus,
  val isFetching: Boolean,
  val onSelectVariant: (String) -> Unit,
  val onFetch: () -> Unit,
)

/**
 * Decides when card detail fetches, and what its price card shows. Design 0004, sections 2 and 3 and Appendix B.
 *
 * A card that is not stored comes with its prices, so this fetches both. By itself it does so at most once each time
 * the screen is opened. In backend mode that is when the card or its prices are not stored or are due. In direct mode
 * it is only when they are not stored, because a request spends the user's credits: a refresh waits for a tap.
 */
@Inject
class CardPricesPresenter(
  private val catalogCardRepository: CatalogCardRepository,
  private val catalogMode: CatalogMode,
  private val catalogStatusPresenter: CatalogStatusPresenter,
  private val fatherTime: FatherTime,
) {

  /** @param known null while it is being read */
  @Composable
  internal fun present(key: CardKey, known: KnownCard?): CardPrices {
    val priceRefresh by rememberRetained {
      catalogCardRepository.observePriceRefresh(listOf(key)).catch { e ->
        bark(LogPriority.WARN, throwable = e) { "Could not read the prices of ${key.value}" }
        emit(PriceRefresh.None)
      }
    }.collectAsRetainedState(null)
    val catalog = catalogStatusPresenter.present()

    // Retained, so that coming back to the screen does not fetch again, and finishes a fetch that it left
    var fetch by rememberRetained { mutableStateOf(Fetch.NotAsked) }
    val startsByItself = fetch == Fetch.NotAsked && known != null && catalog.blocked == null &&
      when (priceRefresh) {
        null, PriceRefresh.None -> false
        PriceRefresh.Automatic -> true
        is PriceRefresh.OnRequest -> !known.hasAllPrices
      }
    val isFetching = fetch == Fetch.Running || startsByItself
    if (isFetching) {
      LaunchedEffect(Unit) {
        fetch = Fetch.Running
        // A card that was reported missing is not asked for again, except when the user does
        val result = if (priceRefresh == PriceRefresh.None && known?.hasAllPrices != true) {
          catalogCardRepository.refresh(listOf(key), withPrices = true)
        } else {
          catalogCardRepository.refreshPrices(listOf(key))
        }
        result.onFailure { e -> bark(LogPriority.WARN, throwable = e) { "Could not fetch ${key.value}" } }
        fetch = Fetch.Done
      }
    }

    var picked by rememberSaveable { mutableStateOf<String?>(null) }
    val isUndecided = known == null || priceRefresh == null
    val state = remember(known, priceRefresh, catalog, isFetching, picked) {
      val variants = (known?.stored?.card ?: known?.snapshot)?.variants.orEmpty()
      val selected = selectedVariant(variants, picked)
      val prices = known?.pricesOf(selected, fatherTime.nowInstant())
        ?: if (isFetching || isUndecided) LoadState.Loading else LoadState.Error
      PriceCardState(
        variants = variants.toOptions(),
        selectedVariant = selected?.name.orEmpty(),
        prices = prices,
        refresh = offer(catalog.blocked, priceRefresh, isFetching, hasFailed = prices == LoadState.Error),
        isRefreshing = isFetching && catalogMode == CatalogMode.Direct && prices is LoadState.Loaded,
      )
    }
    return CardPrices(
      state = state,
      catalog = catalog,
      isFetching = isFetching || isUndecided,
      onSelectVariant = { picked = it },
      onFetch = { fetch = Fetch.Running },
    )
  }

  private fun offer(
    blocked: CatalogNotice.Blocked?,
    priceRefresh: PriceRefresh?,
    isFetching: Boolean,
    hasFailed: Boolean,
  ): RefreshOffer {
    when (blocked) {
      // To the price card these are the same: nothing can be fetched, and something else says why
      CatalogNotice.NoKey, CatalogNotice.NotInBuild -> return RefreshOffer.NoKey
      CatalogNotice.LimitReached, null -> if (catalogMode == CatalogMode.Backend) return RefreshOffer.None
    }
    val credits = when {
      isFetching -> return RefreshOffer.None
      priceRefresh is PriceRefresh.OnRequest -> priceRefresh.credits
      hasFailed -> CreditCosts.CARD
      else -> return RefreshOffer.None
    }
    return if (blocked == null) RefreshOffer.Offered(credits) else RefreshOffer.LimitReached(credits)
  }

  private val KnownCard.hasAllPrices: Boolean get() = stored?.hasAllPrices == true

  /** Whether it worked is not kept: what is stored afterwards tells. */
  private enum class Fetch { NotAsked, Running, Done }
}
