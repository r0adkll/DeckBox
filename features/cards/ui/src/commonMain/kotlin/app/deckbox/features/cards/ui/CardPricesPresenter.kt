package app.deckbox.features.cards.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import app.deckbox.common.compose.rememberRetainedCoroutineScope
import app.deckbox.common.compose.widgets.CatalogStatus
import app.deckbox.common.compose.widgets.CatalogStatusPresenter
import app.deckbox.common.compose.widgets.OnCatalogUnblocked
import app.deckbox.core.cards.Card
import app.deckbox.core.cards.CardAttributes
import app.deckbox.core.cards.CardKey
import app.deckbox.core.catalog.CatalogMode
import app.deckbox.core.catalog.askedByUser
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
import app.deckbox.ui.pricing.refreshOffer
import com.slack.circuit.retained.collectAsRetainedState
import com.slack.circuit.retained.rememberRetained
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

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
 * @property onFetch for a tap, which is always sent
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
 * it is only when they are not stored, because a request spends the user's credits: a refresh waits for a tap. So do
 * prices of a card that the user only swiped to, and those that the daily limit held back when the card was opened,
 * unless the user raises it.
 */
@Inject
class CardPricesPresenter(
  private val catalogCardRepository: CatalogCardRepository,
  private val catalogMode: CatalogMode,
  private val catalogStatusPresenter: CatalogStatusPresenter,
  private val fatherTime: FatherTime,
) {

  /**
   * @param known null while it is being read
   * @param isOpened whether the user opened the card, and did not only swipe to it
   */
  @Composable
  internal fun present(key: CardKey, known: KnownCard?, isOpened: Boolean = true): CardPrices {
    val priceRefresh by rememberRetained {
      catalogCardRepository.observePriceRefresh(listOf(key)).catch { e ->
        bark(LogPriority.WARN, throwable = e) { "Could not read the prices of ${key.value}" }
        emit(PriceRefresh.None)
      }
    }.collectAsRetainedState(null)
    val isReportedMissing by rememberRetained {
      catalogCardRepository.observeMissing(listOf(key)).map { key in it }.catch { e ->
        bark(LogPriority.WARN, throwable = e) { "Could not read whether ${key.value} is missing" }
        emit(false)
      }
    }.collectAsRetainedState(null)
    val catalog = catalogStatusPresenter.present()

    // In direct mode, whether a tap has to come first
    var isHeldBack by rememberRetained { mutableStateOf(false) }
    LaunchedEffect(catalog.blocked) { if (catalog.blocked != null) isHeldBack = true }
    OnCatalogUnblocked(catalog) { isHeldBack = false }

    // Retained with its scope, so that a fetch goes on while another screen is shown and is never sent twice
    val scope = rememberRetainedCoroutineScope()
    var fetch by rememberRetained { mutableStateOf<Fetch>(Fetch.NotAsked) }
    suspend fun request(): Result<Unit> =
      // A card that was reported missing is not asked for again, except when the user does
      if (priceRefresh == PriceRefresh.None && known?.hasAllPrices != true) {
        catalogCardRepository.refresh(listOf(key), withPrices = true)
      } else {
        catalogCardRepository.refreshPrices(listOf(key))
      }
    fun fetch(isByUser: Boolean) {
      if (fetch == Fetch.Running) return
      (fetch as? Fetch.Done)?.failure?.let(catalog.forget)
      fetch = Fetch.Running
      scope.launch {
        val result = if (isByUser) askedByUser { request() } else request()
        result.onFailure { e -> bark(LogPriority.WARN, throwable = e) { "Could not fetch ${key.value}" } }
        fetch = Fetch.Done(result.exceptionOrNull())
      }
    }
    val startsByItself = fetch == Fetch.NotAsked && known != null && catalog.blocked == null &&
      when (priceRefresh) {
        null, PriceRefresh.None -> false
        PriceRefresh.Automatic -> true
        is PriceRefresh.OnRequest -> !known.hasAllPrices && isOpened && !isHeldBack
      }
    if (startsByItself) LaunchedEffect(Unit) { fetch(isByUser = false) }
    val isFetching = fetch == Fetch.Running || startsByItself

    var picked by rememberSaveable { mutableStateOf<String?>(null) }
    val isUndecided = known == null || priceRefresh == null || isReportedMissing == null
    val state = remember(known, priceRefresh, isReportedMissing, catalog, fetch, isFetching, picked) {
      // The stored card even when it is unreadable, because its prices are not
      val card = known?.stored?.card ?: known?.snapshot
      val variants = card?.variants.orEmpty()
      val selected = card?.selectedVariant(picked)
      val prices = known?.pricesOf(selected, fatherTime.nowInstant())
        ?: if (isFetching || isUndecided) LoadState.Loading else LoadState.Error
      PriceCardState(
        variants = variants.toOptions(),
        selectedVariant = selected?.name.orEmpty(),
        prices = prices,
        refresh = catalog.refreshOffer(credits(priceRefresh, isFetching, hasFailed = prices == LoadState.Error)),
        isRefreshing = isFetching && catalogMode == CatalogMode.Direct && prices is LoadState.Loaded,
        isMissing = prices == LoadState.Error && isReportedMissing == true,
        isNotAskedFor = prices == LoadState.Error && fetch == Fetch.NotAsked && priceRefresh is PriceRefresh.OnRequest,
      )
    }
    return CardPrices(
      state = state,
      catalog = catalog,
      isFetching = isFetching || isUndecided,
      onSelectVariant = { picked = it },
      onFetch = { fetch(isByUser = true) },
    )
  }

  /** What a refresh costs, or null if none is offered. */
  private fun credits(priceRefresh: PriceRefresh?, isFetching: Boolean, hasFailed: Boolean): Int? = when {
    catalogMode == CatalogMode.Backend || isFetching -> null
    priceRefresh is PriceRefresh.OnRequest -> priceRefresh.credits
    hasFailed -> CreditCosts.CARD
    else -> null
  }

  private val KnownCard.hasAllPrices: Boolean get() = stored?.hasAllPrices == true

  private sealed interface Fetch {
    data object NotAsked : Fetch
    data object Running : Fetch

    /** What is stored afterwards tells whether it worked. [failure] is for asking again. */
    class Done(val failure: Throwable?) : Fetch
  }
}
