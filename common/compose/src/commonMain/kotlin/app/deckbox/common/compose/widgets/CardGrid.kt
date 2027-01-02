package app.deckbox.common.compose.widgets

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.RememberObserver
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.paging.LoadState as PagingLoadState
import androidx.paging.PagingData
import androidx.paging.cachedIn
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.paging.compose.itemKey
import app.deckbox.core.cards.Card
import app.deckbox.core.cards.CardKey
import app.deckbox.core.coroutines.LoadState
import com.slack.circuit.retained.rememberRetained
import com.valentinilk.shimmer.shimmer
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow

private const val DEFAULT_COLUMNS = 4
private val ItemSpacing = 8.dp

/** The numbers on a card's tile, as in [CardTile]. */
data class CardCounts(
  val count: Int,
  val collected: Int?,
)

/**
 * Collects [pages] and keeps what has loaded while the screen is on the back stack. Circuit takes the screen out of the
 * composition there, and collecting the pages of a repository again makes its requests again.
 *
 * @param pages has to be the same instance in each composition, and when the screen comes back. Retain it in the
 * presenter
 */
@Composable
fun <T : Any> rememberRetainedPagingItems(pages: Flow<PagingData<T>>): LazyPagingItems<T> {
  // Keyed because `rememberRetained` doesn't tell the old value that it is forgotten when only its inputs change
  val cachedPages = key(pages) {
    rememberRetained { CachedPages(pages) }
  }
  return cachedPages.flow.collectAsLazyPagingItems()
}

private class CachedPages<T : Any>(pages: Flow<PagingData<T>>) : RememberObserver {
  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

  val flow: Flow<PagingData<T>> = pages.cachedIn(scope)

  override fun onRemembered() = Unit
  override fun onForgotten() = scope.cancel()
  override fun onAbandoned() = scope.cancel()
}

/**
 * Whether there is nothing to show yet. Reading what is stored counts as well as a request: a list that is already
 * stored makes no request, and its cards still take a moment.
 */
val LazyPagingItems<*>.isFirstPageLoading: Boolean
  get() = itemCount == 0 &&
    (loadState.refresh is PagingLoadState.Loading || loadState.source.refresh is PagingLoadState.Loading)

/**
 * A grid of cards that load in pages as the user scrolls, such as a search. Design 0006, section 3.
 *
 * @param cards from [rememberRetainedPagingItems]. A screen can use the same object to refresh, and to see an error
 * @param isPaused whether scrolling loads no further page. It goes on when this ends
 * @param counts the numbers on a card's tile; null for none. [itemContent] replaces them
 * @param headerContent scrolls with the cards, and is shown in every state
 * @param footerContent comes after the cards that have loaded
 * @param emptyContent shown when nothing was found, and when the first page failed to load
 * @param itemContent draws a card in place of the tile
 */
@Composable
fun CardGrid(
  cards: LazyPagingItems<Card>,
  onClick: (Card) -> Unit,
  modifier: Modifier = Modifier,
  onLongClick: ((Card) -> Unit)? = null,
  state: LazyGridState = rememberLazyGridState(),
  contentPadding: PaddingValues = PaddingValues(),
  columns: Int = DEFAULT_COLUMNS,
  isPaused: Boolean = false,
  counts: (CardKey) -> CardCounts? = { null },
  headerContent: LazyGridScope.() -> Unit = {},
  footerContent: LazyGridScope.() -> Unit = {},
  emptyContent: @Composable () -> Unit = { DefaultEmptyView() },
  itemContent: (@Composable (Card) -> Unit)? = null,
) {
  CardGrid(
    isLoading = cards.isFirstPageLoading,
    isEmpty = cards.itemCount == 0,
    modifier = modifier,
    state = state,
    contentPadding = contentPadding,
    columns = columns,
    emptyContent = emptyContent,
  ) {
    headerContent()
    items(
      count = cards.itemCount,
      key = cards.itemKey { it.gridKey },
    ) { index ->
      // Only reading a card with `get` tells Paging where the user is
      val card = if (isPaused) cards.peek(index) else cards[index]
      if (card != null && itemContent != null) {
        itemContent(card)
        return@items
      }
      val cardCounts = card?.let { counts(it.key) }
      CardTile(
        card = card,
        onClick = { card?.let(onClick) },
        onLongClick = if (card != null && onLongClick != null) ({ onLongClick(card) }) else null,
        count = cardCounts?.count,
        collected = cardCounts?.collected,
      )
    }
    footerContent()
  }
}

/**
 * A grid of cards that are all loaded together, such as an expansion. Design 0006, section 3.
 *
 * @param cards without duplicates
 * @param headerContent scrolls with the cards, and is shown in every state
 * @param emptyContent shown when there are no cards, and when they failed to load
 */
@Composable
fun CardGrid(
  cards: LoadState<out List<Card>>,
  onClick: (Card) -> Unit,
  modifier: Modifier = Modifier,
  state: LazyGridState = rememberLazyGridState(),
  contentPadding: PaddingValues = PaddingValues(),
  columns: Int = DEFAULT_COLUMNS,
  headerContent: LazyGridScope.() -> Unit = {},
  emptyContent: @Composable () -> Unit = { DefaultEmptyView() },
  itemContent: @Composable (Card) -> Unit = { card -> CardTile(card, onClick = { onClick(card) }) },
) {
  val loaded = (cards as? LoadState.Loaded)?.data.orEmpty()
  CardGrid(
    isLoading = cards is LoadState.Loading,
    isEmpty = loaded.isEmpty(),
    modifier = modifier,
    state = state,
    contentPadding = contentPadding,
    columns = columns,
    emptyContent = emptyContent,
  ) {
    headerContent()
    items(loaded, key = { it.gridKey }) { itemContent(it) }
  }
}

/** A string, because Android saves the keys of a grid in a `Bundle`, which cannot hold a [CardKey]. */
private val Card.gridKey: String get() = key.value

@Composable
private fun CardGrid(
  isLoading: Boolean,
  isEmpty: Boolean,
  modifier: Modifier,
  state: LazyGridState,
  contentPadding: PaddingValues,
  columns: Int,
  emptyContent: @Composable () -> Unit,
  content: LazyGridScope.() -> Unit,
) {
  Box(modifier.fillMaxSize()) {
    LazyVerticalGrid(
      columns = GridCells.Fixed(columns),
      state = state,
      contentPadding = contentPadding,
      verticalArrangement = Arrangement.spacedBy(ItemSpacing),
      horizontalArrangement = Arrangement.spacedBy(ItemSpacing),
      modifier = Modifier.fillMaxSize(),
      content = content,
    )
    if (isLoading) {
      ShimmerLoadingGrid(columns, contentPadding, Modifier.fillMaxSize())
    } else if (isEmpty) {
      emptyContent()
    }
  }
}

/** Placeholders for the cards of a grid that is loading. */
@Composable
private fun ShimmerLoadingGrid(
  columns: Int,
  contentPadding: PaddingValues,
  modifier: Modifier,
) = with(LocalDensity.current) {
  BoxWithConstraints(modifier = modifier) {
    // Compute size info
    val unPaddedWidth = maxWidth.toPx() - ((columns - 1) * ItemSpacing.toPx())
    val cardWidth = unPaddedWidth / columns
    val cardHeight = cardWidth / CardAspectRatio

    // Compute rows
    val rows = floor(maxHeight.toPx() / cardHeight).roundToInt()

    Column(
      modifier = Modifier
        .fillMaxSize()
        .padding(contentPadding)
        .shimmer(),
      verticalArrangement = Arrangement.spacedBy(ItemSpacing),
    ) {
      repeat(rows) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(ItemSpacing),
        ) {
          repeat(columns) {
            Box(
              Modifier
                .weight(1f)
                .aspectRatio(CardAspectRatio)
                .clip(RoundedCornerShape(CardCornerRadius))
                .background(Color.LightGray),
            )
          }
        }
      }
    }
  }
}
