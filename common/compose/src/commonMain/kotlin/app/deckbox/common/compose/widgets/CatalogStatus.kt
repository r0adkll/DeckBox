package app.deckbox.common.compose.widgets

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.paging.LoadState as PagingLoadState
import androidx.paging.compose.LazyPagingItems
import app.deckbox.core.catalog.CatalogAccess
import app.deckbox.core.catalog.CatalogAccessState
import app.deckbox.core.catalog.CatalogConnection
import app.deckbox.core.catalog.CatalogMode
import app.deckbox.core.catalog.Freshness
import app.deckbox.core.time.FatherTime
import app.deckbox.core.time.nowInstant
import app.deckbox.network.catalog.ChargedFailures
import app.deckbox.network.catalog.NoChargedFailures
import app.deckbox.network.catalog.UnsearchableTextException
import app.deckbox.network.catalog.UnsupportedSearchException
import app.deckbox.network.direct.CreditCosts
import deckbox.common.compose.generated.resources.Res
import deckbox.common.compose.generated.resources.cards_error_message
import deckbox.common.compose.generated.resources.cards_later_page_error_message
import deckbox.common.compose.generated.resources.catalog_search_characters
import deckbox.common.compose.generated.resources.catalog_search_refused
import dev.zacsweers.metro.Inject
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * What a screen has to say about the catalog, apart from what it shows of it.
 *
 * @property blocked why nothing can be fetched. Say so where something is not stored, and not where it is
 * @property offer goes above stored data that is past its window, in direct mode
 * @property canOpenSettings whether [blocked] and [offer] may lead to settings
 * @property userUnblocks in direct mode, how many times the user has ended a block: see [CatalogAccessState]. Null in
 * backend mode, where it does not matter why one ended. For [OnCatalogUnblocked]
 * @property totalCount how many items what the screen shows has in the catalog, or null if that is not stored
 * @property forget as [ChargedFailures.forget]: to be called when the user taps *Retry*, with the failure that is shown,
 * before the request is made again
 */
@Immutable
data class CatalogStatus(
  val blocked: CatalogNotice.Blocked? = null,
  val offer: CatalogNotice.RefreshOffered? = null,
  val canOpenSettings: Boolean = false,
  val userUnblocks: Int? = null,
  val totalCount: Int? = null,
  val forget: (Throwable) -> Unit = NoChargedFailures::forget,
) {

  /** Whether each request costs the user, as in direct mode. It has to name its cost then, and wait for a tap. */
  val spendsCredits: Boolean get() = userUnblocks != null
}

/** Works out the [CatalogStatus] of a screen. It makes no request. */
@Inject
class CatalogStatusPresenter(
  private val connection: CatalogConnection,
  private val mode: CatalogMode,
  private val fatherTime: FatherTime,
  private val chargedFailures: ChargedFailures,
) {

  /**
   * @param freshness of the stored data that the screen shows, or null if there is none or it cannot be refreshed
   * @param credits what refreshing it costs
   * @param totalCount as [CatalogStatus.totalCount]
   */
  @Composable
  fun present(freshness: Freshness? = null, credits: Int = 0, totalCount: Int? = null): CatalogStatus {
    val state by remember { connection.observeAccess() }.collectAsState()
    val access = state.access
    return remember(state, freshness, credits, totalCount) {
      CatalogStatus(
        blocked = access.notice,
        offer = freshness
          // Without a key no refresh is offered: design 0005, section 5. In backend mode it happens by itself
          ?.takeIf { mode == CatalogMode.Direct && it.isStale(fatherTime.nowInstant()) }
          ?.takeIf { access == CatalogAccess.Allowed || access == CatalogAccess.LimitReached }
          ?.let { CatalogNotice.RefreshOffered(it.fetchedAt, credits, access == CatalogAccess.LimitReached) },
        canOpenSettings = connection.isInSettings,
        userUnblocks = state.userUnblocks.takeIf { mode == CatalogMode.Direct },
        totalCount = totalCount,
        forget = chargedFailures::forget,
      )
    }
  }

  private val CatalogAccess.notice: CatalogNotice.Blocked?
    get() = when (this) {
      CatalogAccess.Allowed -> null
      CatalogAccess.NotInBuild -> CatalogNotice.NotInBuild
      CatalogAccess.NoKey -> CatalogNotice.NoKey
      CatalogAccess.LimitReached -> CatalogNotice.LimitReached
    }
}

/**
 * Calls [onUnblocked] when requests can be sent again, such as after a key was saved, so that a screen does not go on
 * showing a failure whose reason is gone. Also when that happened while the screen was on the back stack.
 *
 * In direct mode a request costs the user a credit. So there it is called only if the user ended the block, and not
 * when the day's count started again: then the screen waits for a tap. Design 0005, amendment 4, A11.
 *
 * @param isPaused whether to wait with the call until this ends
 */
@Composable
fun OnCatalogUnblocked(status: CatalogStatus, isPaused: Boolean = false, onUnblocked: () -> Unit) {
  val isBlocked = status.blocked != null
  var wasBlocked by rememberSaveable { mutableStateOf(isBlocked) }
  val unblocks = status.userUnblocks
  var seenUnblocks by rememberSaveable { mutableStateOf(unblocks) }
  LaunchedEffect(isBlocked, unblocks, isPaused) {
    if (isPaused) return@LaunchedEffect
    val isByUser = unblocks == null || unblocks > (seenUnblocks ?: 0)
    if (wasBlocked && !isBlocked && isByUser) onUnblocked()
    wasBlocked = isBlocked
    seenUnblocks = unblocks
  }
}

/**
 * [OnCatalogUnblocked] for the pages of a listing. In direct mode it does not repeat a refresh of [cards] that are
 * stored: that one has a cost that the user has to see first, so the offer stands again instead. Nor does it repeat a
 * request that failed for another reason than the block.
 *
 * @param isPaused whether to wait, because the user is leaving [cards] for another search
 */
@Composable
fun RetryOnceUnblocked(cards: LazyPagingItems<*>, status: CatalogStatus, isPaused: Boolean = false) =
  OnCatalogUnblocked(status, isPaused) {
    val isFailedRefresh = cards.itemCount > 0 && cards.loadState.refresh is PagingLoadState.Error
    val failures = listOfNotNull(cards.loadState.refresh.failure, cards.loadState.append.failure)
    if (!status.spendsCredits || !isFailedRefresh && failures.all(status::repeatsOnceUnblocked)) cards.retry()
  }

/**
 * Takes the place of everything a screen could not load: why the catalog cannot be asked, or else [message] and a way
 * to try again.
 *
 * @param retry what trying again costs, or that it would fail again. Then a block is not why, and is not mentioned
 */
@Composable
fun CatalogErrorView(
  status: CatalogStatus,
  message: String,
  onRetry: () -> Unit,
  onOpenSettings: () -> Unit,
  modifier: Modifier = Modifier,
  retry: RetryOption = RetryOption.Free,
) {
  Box(
    contentAlignment = Alignment.Center,
    modifier = modifier
      .fillMaxSize()
      .verticalScroll(rememberScrollState()),
  ) {
    CatalogError(status, message, onRetry, onOpenSettings, retry = retry)
  }
}

/**
 * [CatalogErrorView] as high as it needs, for a place among other content.
 */
@Composable
fun CatalogError(
  status: CatalogStatus,
  message: String,
  onRetry: () -> Unit,
  onOpenSettings: () -> Unit,
  modifier: Modifier = Modifier,
  retry: RetryOption = RetryOption.Free,
) {
  val blocked = status.blocked
  if (blocked != null && retry != RetryOption.None) {
    CatalogNotice(
      notice = blocked,
      onOpenSettings = onOpenSettings.takeIf { status.canOpenSettings },
      onRefresh = {},
      modifier = modifier,
    )
  } else {
    ErrorView(message, onRetry, modifier, retry)
  }
}

private val PagingLoadState.failure: Throwable? get() = (this as? PagingLoadState.Error)?.error

/** A page of an expansion costs the same as one of a search. */
private val PageCost = RetryOption.Costs(CreditCosts.SEARCH_PAGE)

/** What to say about cards that failed to load: that the search cannot be made, or else [other]. */
@Composable
private fun Throwable?.message(other: StringResource): String = stringResource(
  when (this) {
    is UnsearchableTextException -> Res.string.catalog_search_characters
    is UnsupportedSearchException -> Res.string.catalog_search_refused
    else -> other
  },
)

/** What a tap on a button beside [failure] does: it forgets that one, and then [send]s the request again. */
private fun CatalogStatus.tryAgain(failure: Throwable?, isPaused: Boolean, send: () -> Unit) {
  if (isPaused) return
  failure?.let(forget)
  send()
}

/** Whether the first page failed, so that an empty list does not mean that there are no cards. */
val LazyPagingItems<*>.hasFirstPageFailed: Boolean
  get() = itemCount == 0 && loadState.refresh is PagingLoadState.Error

/**
 * Takes the place of cards whose first page failed.
 *
 * @param isPaused whether trying again does nothing, because the user is leaving [cards] for another search
 */
@Composable
fun CardsErrorView(
  cards: LazyPagingItems<*>,
  status: CatalogStatus,
  onOpenSettings: () -> Unit,
  modifier: Modifier = Modifier,
  isPaused: Boolean = false,
) {
  val failure = cards.loadState.refresh.failure
  CatalogErrorView(
    status = status,
    message = failure.message(Res.string.cards_error_message),
    onRetry = { status.tryAgain(failure, isPaused, cards::retry) },
    onOpenSettings = onOpenSettings,
    modifier = modifier,
    retry = status.retryAfter(failure, PageCost),
  )
}

/**
 * Goes after the cards when the next page of them failed, or when they end early because their refresh failed: Paging
 * then does not ask for the next page. Trying again would repeat that refresh, so where it has a cost this says it.
 *
 * @param isPaused as in [CardsErrorView]
 */
fun LazyGridScope.laterPageError(
  cards: LazyPagingItems<*>,
  status: CatalogStatus,
  onOpenSettings: () -> Unit,
  isPaused: Boolean = false,
) {
  val isCutShort = cards.loadState.refresh is PagingLoadState.Error && (status.totalCount ?: 0) > cards.itemCount
  if (cards.itemCount == 0 || !isCutShort && cards.loadState.append !is PagingLoadState.Error) return
  val offer = status.offer
  item(key = "LaterPageError", span = { GridItemSpan(maxLineSpan) }) {
    if (isCutShort && offer != null) {
      RefreshOffer(cards, offer, status, onOpenSettings, isPaused, Modifier.padding(vertical = 16.dp))
      return@item
    }
    val failure = cards.loadState.append.failure ?: cards.loadState.refresh.failure
    CatalogError(
      status = status,
      message = failure.message(Res.string.cards_later_page_error_message),
      onRetry = { status.tryAgain(failure, isPaused, cards::retry) },
      onOpenSettings = onOpenSettings,
      modifier = Modifier.padding(vertical = 16.dp),
      retry = status.retryAfter(failure, PageCost),
    )
  }
}

/**
 * Goes before stored cards that the user can refresh. The refresh is that of [cards].
 *
 * @param isPaused as in [CardsErrorView]
 */
fun LazyGridScope.refreshOffer(
  cards: LazyPagingItems<*>,
  status: CatalogStatus,
  onOpenSettings: () -> Unit,
  isPaused: Boolean = false,
) {
  val offer = status.offer
  if (offer == null || cards.itemCount == 0) return
  item(key = "RefreshOffer", span = { GridItemSpan(maxLineSpan) }) {
    RefreshOffer(cards, offer, status, onOpenSettings, isPaused)
  }
}

@Composable
private fun RefreshOffer(
  cards: LazyPagingItems<*>,
  offer: CatalogNotice.RefreshOffered,
  status: CatalogStatus,
  onOpenSettings: () -> Unit,
  isPaused: Boolean,
  modifier: Modifier = Modifier,
) = CatalogNotice(
  notice = offer.copy(
    isRefreshing = cards.loadState.refresh is PagingLoadState.Loading,
    hasFailed = cards.loadState.refresh is PagingLoadState.Error,
  ),
  onOpenSettings = onOpenSettings.takeIf { status.canOpenSettings },
  onRefresh = { status.tryAgain(cards.loadState.refresh.failure, isPaused, cards::refresh) },
  modifier = modifier,
)
