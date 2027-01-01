package app.deckbox.ui.browse

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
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
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.dp
import app.deckbox.common.compose.widgets.AdaptiveExpandedThreshold
import app.deckbox.common.compose.widgets.CardCounts
import app.deckbox.common.compose.widgets.CardGrid
import app.deckbox.common.compose.widgets.DefaultEmptyView
import app.deckbox.common.compose.widgets.DismissableSnackbarHost
import app.deckbox.common.compose.widgets.FilterIcon
import app.deckbox.common.compose.widgets.GridStyleDropdownIconButton
import app.deckbox.common.compose.widgets.SearchBar
import app.deckbox.common.compose.widgets.SearchBarHeight
import app.deckbox.common.compose.widgets.SearchEmptyView
import app.deckbox.common.compose.widgets.rememberRetainedPagingItems
import app.deckbox.common.screens.BrowseScreen
import app.deckbox.core.di.UiScope
import app.deckbox.core.settings.columnsForStyles
import app.deckbox.games.api.ui.GameScope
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

  Scaffold(
    topBar = { BrowseTopBar(state) },
    snackbarHost = { DismissableSnackbarHost(snackbarHostState) },
    containerColor = MaterialTheme.colorScheme.surface,
    // Without the bottom navigation, nothing else keeps clear of the system's bar
    contentWindowInsets = if (state.isEditing) WindowInsets.navigationBars else WindowInsets(0),
    modifier = modifier,
  ) { paddingValues ->
    BrowseCards(state, paddingValues)
  }

  FilterSheet(
    state = state.filterUiState,
    snackbarHostState = snackbarHostState,
    fixedFilter = state.picker?.let { picker -> { PickerChip(picker) } },
  )
}

@Composable
private fun BrowseTopBar(state: BrowseUiState) {
  Column(
    Modifier
      .windowInsetsPadding(WindowInsets.statusBars)
      .padding(horizontal = ScreenPadding),
  ) {
    SearchBar(
      initialValue = state.query,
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
          IconButton(onClick = { state.filterUiState.eventSink(FilterUiEvent.Open) }) {
            FilterIcon(isEmpty = state.filterUiState.applied.selections.isEmpty())
          }
        }
      },
    )
    if (state.picker != null) {
      PickerChip(state.picker, Modifier.padding(top = 8.dp))
    }
  }
}

/** @param paddingValues what the top bar and the system's bars cover */
@Composable
private fun BrowseCards(state: BrowseUiState, paddingValues: PaddingValues) {
  val focusManager = LocalFocusManager.current
  val gridState = rememberLazyGridState()
  val isScrolled by remember {
    derivedStateOf { gridState.firstVisibleItemIndex > 0 || gridState.firstVisibleItemScrollOffset > 0 }
  }
  LaunchedEffect(isScrolled) {
    if (isScrolled) {
      focusManager.clearFocus()
    }
  }

  // Cards scroll away behind the round search bar, but not behind a chip under it
  val overlap = if (state.picker == null) SearchBarHeight / 2 else 0.dp

  BoxWithConstraints(Modifier.fillMaxSize()) {
    CardGrid(
      cards = rememberRetainedPagingItems(state.cards),
      onClick = { card -> state.eventSink(BrowseUiEvent.CardClicked(card)) },
      onLongClick = { card -> state.eventSink(BrowseUiEvent.CardLongClicked(card)) },
      contentPadding = PaddingValues(
        start = ScreenPadding,
        end = ScreenPadding,
        top = ScreenPadding + overlap,
        bottom = ScreenPadding + paddingValues.calculateBottomPadding(),
      ),
      columns = state.cardGridStyle.columnsForStyles(isLarge = maxWidth > AdaptiveExpandedThreshold),
      counts = { key -> state.counts[key]?.let { CardCounts(count = it, collected = null) } },
      emptyContent = {
        if (state.query != null || state.filterUiState.applied.selections.isNotEmpty()) {
          SearchEmptyView(
            query = state.query,
            modifier = Modifier.imePadding(),
          )
        } else {
          DefaultEmptyView()
        }
      },
      state = gridState,
      modifier = Modifier.padding(top = paddingValues.calculateTopPadding() - overlap),
    )
  }
}
