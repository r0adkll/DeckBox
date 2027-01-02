package app.deckbox.ui.browse

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.dp
import androidx.paging.compose.LazyPagingItems
import app.deckbox.common.compose.widgets.AdaptiveExpandedThreshold
import app.deckbox.common.compose.widgets.CardCounts
import app.deckbox.common.compose.widgets.CardGrid
import app.deckbox.common.compose.widgets.CardsErrorView
import app.deckbox.common.compose.widgets.DefaultEmptyView
import app.deckbox.common.compose.widgets.DismissableSnackbarHost
import app.deckbox.common.compose.widgets.FilterIcon
import app.deckbox.common.compose.widgets.GridStyleDropdownIconButton
import app.deckbox.common.compose.widgets.LanguageScopeSwitch
import app.deckbox.common.compose.widgets.RetryOnceUnblocked
import app.deckbox.common.compose.widgets.SearchBar
import app.deckbox.common.compose.widgets.SearchBarHeight
import app.deckbox.common.compose.widgets.SearchEmptyView
import app.deckbox.common.compose.widgets.hasFirstPageFailed
import app.deckbox.common.compose.widgets.isFirstPageLoading
import app.deckbox.common.compose.widgets.laterPageError
import app.deckbox.common.compose.widgets.refreshOffer
import app.deckbox.common.compose.widgets.rememberRetainedPagingItems
import app.deckbox.common.screens.BrowseScreen
import app.deckbox.core.cards.Card
import app.deckbox.core.di.UiScope
import app.deckbox.core.settings.columnsForStyles
import app.deckbox.features.settings.api.GameSettings.Companion.ENGLISH
import app.deckbox.games.api.ui.GameScope
import app.deckbox.ui.filter.sheet.AppliedFilters
import app.deckbox.ui.filter.sheet.FilterSheet
import app.deckbox.ui.filter.sheet.FilterUiEvent
import com.slack.circuit.codegen.annotations.CircuitInject
import deckbox.ui.browse.generated.resources.Res
import deckbox.ui.browse.generated.resources.browse_back
import deckbox.ui.browse.generated.resources.browse_search_hint
import org.jetbrains.compose.resources.stringResource

private val ScreenPadding = 16.dp

@CircuitInject(BrowseScreen::class, UiScope::class)
@Composable
internal fun Browse(
  state: BrowseUiState,
  modifier: Modifier = Modifier,
) = GameScope(state.game) {
  val snackbarHostState = remember { SnackbarHostState() }
  val cards = rememberRetainedPagingItems(state.cards)
  val hasFilterRow = hasFilterRow(state, cards)
  var removals by remember { mutableIntStateOf(0) }

  Scaffold(
    topBar = {
      BrowseTopBar(state, hasFilterRow, onRemoveFilters = { removals++ })
      ResultsAnnouncement(state, cards, removals)
    },
    snackbarHost = { DismissableSnackbarHost(snackbarHostState) },
    containerColor = MaterialTheme.colorScheme.surface,
    // Without the bottom navigation, nothing else keeps clear of the system's bar
    contentWindowInsets = if (state.isEditing) WindowInsets.navigationBars else WindowInsets(0),
    modifier = modifier,
  ) { paddingValues ->
    BrowseCards(state, cards, hasFilterRow, paddingValues)
  }

  FilterSheet(
    state = state.filterUiState,
    snackbarHostState = snackbarHostState,
    fixedFilter = state.picker?.let { picker -> { PickerChip(picker) } },
  )
}

@Composable
private fun BrowseTopBar(state: BrowseUiState, hasFilterRow: Boolean, onRemoveFilters: () -> Unit) {
  val filterButton = remember { FocusRequester() }
  Column(
    Modifier
      .windowInsetsPadding(WindowInsets.statusBars)
      .padding(horizontal = ScreenPadding),
  ) {
    SearchBar(
      initialValue = state.typedQuery,
      onQueryUpdated = { query -> state.eventSink(BrowseUiEvent.SearchUpdated(query)) },
      onQueryCleared = { state.eventSink(BrowseUiEvent.SearchCleared) },
      leading = {
        if (state.isEditing) {
          IconButton(onClick = { state.eventSink(BrowseUiEvent.NavigateBack) }) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(Res.string.browse_back))
          }
        } else {
          Icon(Icons.Rounded.Search, contentDescription = null)
        }
      },
      isLeadingButton = state.isEditing,
      placeholder = { Text(stringResource(Res.string.browse_search_hint)) },
      trailing = {
        Row(Modifier.padding(end = 4.dp)) {
          GridStyleDropdownIconButton(
            selected = state.cardGridStyle,
            onOptionClick = { style -> state.eventSink(BrowseUiEvent.GridStyleChanged(style)) },
          )
          IconButton(
            onClick = { state.filterUiState.eventSink(FilterUiEvent.Open) },
            modifier = Modifier.focusRequester(filterButton),
          ) {
            FilterIcon(isEmpty = state.filterUiState.appliedFilters.isEmpty())
          }
        }
      },
    )
    if (state.hasScopeRow) {
      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.padding(top = 8.dp),
      ) {
        state.languageScope?.let { scope ->
          LanguageScopeSwitch(scope, onLanguageChange = { state.eventSink(BrowseUiEvent.LanguageChanged(it)) })
        }
        state.picker?.let { PickerChip(it) }
      }
    }
    if (hasFilterRow) AppliedFilters(state.filterUiState, filterButton, onRemove = onRemoveFilters)
  }
}

/** Whether something under the search bar says which cards are searched. */
private val BrowseUiState.hasScopeRow: Boolean get() = languageScope != null || picker != null

/**
 * Whether there is a row for applied filters. When the last one is removed it stays until the next results are there.
 * The cards then move once, and not under the finger that removed it.
 */
@Composable
private fun hasFilterRow(state: BrowseUiState, cards: LazyPagingItems<*>): Boolean {
  var hadRow by remember { mutableStateOf(false) }
  val hasRow = state.filterUiState.appliedFilters.isNotEmpty() ||
    hadRow && (state.isSearchPending || cards.isFirstPageLoading)
  SideEffect { hadRow = hasRow }
  return hasRow
}

/** @param paddingValues what the top bar and the system's bars cover */
@Composable
private fun BrowseCards(
  state: BrowseUiState,
  cards: LazyPagingItems<Card>,
  hasFilterRow: Boolean,
  paddingValues: PaddingValues,
) {
  val focusManager = LocalFocusManager.current
  // Other cards start at the top, also when the language was changed on another screen
  val gridState = key(state.languageScope?.selected ?: ENGLISH) { rememberLazyGridState() }
  val isScrolled by remember(gridState) {
    derivedStateOf { gridState.firstVisibleItemIndex > 0 || gridState.firstVisibleItemScrollOffset > 0 }
  }
  LaunchedEffect(isScrolled) {
    if (isScrolled) {
      focusManager.clearFocus()
    }
  }

  // Cards scroll away behind the round search bar, but not behind what is under it
  val overlap = if (state.hasScopeRow || hasFilterRow) 0.dp else SearchBarHeight / 2

  // They are about to be replaced, and a request for them would pay for a search that the user has left
  val isPaused = state.isSearchPending
  val onOpenSettings = { state.eventSink(BrowseUiEvent.OpenDirectModeSettings) }
  RetryOnceUnblocked(cards, state.catalog, isPaused)

  BoxWithConstraints(Modifier.fillMaxSize()) {
    CardGrid(
      cards = cards,
      onClick = { card -> state.eventSink(BrowseUiEvent.CardClicked(card)) },
      onLongClick = { card -> state.eventSink(BrowseUiEvent.CardLongClicked(card)) },
      contentPadding = PaddingValues(
        start = ScreenPadding,
        end = ScreenPadding,
        top = ScreenPadding + overlap,
        bottom = ScreenPadding + paddingValues.calculateBottomPadding(),
      ),
      columns = state.cardGridStyle.columnsForStyles(isLarge = maxWidth > AdaptiveExpandedThreshold),
      isPaused = isPaused,
      counts = { key -> state.counts[key]?.let { CardCounts(count = it, collected = null) } },
      headerContent = {
        // Without cards, the loading grid or the empty view would be drawn over it
        if (state.showJapaneseTip && cards.itemCount > 0) {
          item(key = "JapaneseTip", span = { GridItemSpan(maxLineSpan) }) { JapaneseTip(state) }
        }
        refreshOffer(cards, state.catalog, onOpenSettings, isPaused)
      },
      footerContent = { laterPageError(cards, state.catalog, onOpenSettings, isPaused) },
      emptyContent = {
        Column {
          if (state.showJapaneseTip) {
            JapaneseTip(
              state,
              Modifier.padding(start = ScreenPadding, end = ScreenPadding, top = ScreenPadding + overlap),
            )
          }
          if (cards.hasFirstPageFailed) {
            CardsErrorView(cards, state.catalog, onOpenSettings, Modifier.imePadding(), isPaused)
          } else if (state.query != null || state.isFiltered) {
            SearchEmptyView(
              query = state.query,
              modifier = Modifier.imePadding(),
            )
          } else {
            DefaultEmptyView()
          }
        }
      },
      state = gridState,
      modifier = Modifier.padding(top = paddingValues.calculateTopPadding() - overlap),
    )
  }
}

@Composable
private fun JapaneseTip(state: BrowseUiState, modifier: Modifier = Modifier) = JapaneseTip(
  onOpenSettings = { state.eventSink(BrowseUiEvent.OpenLanguageSettings) },
  onDismiss = { state.eventSink(BrowseUiEvent.JapaneseTipDismissed) },
  modifier = modifier,
)
