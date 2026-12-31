package app.deckbox.ui.browse

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import app.deckbox.common.compose.PlatformBackHandler
import app.deckbox.common.compose.widgets.AdaptiveExpandedThreshold
import app.deckbox.common.compose.widgets.CardCounts
import app.deckbox.common.compose.widgets.DefaultEmptyView
import app.deckbox.common.compose.widgets.FilterIcon
import app.deckbox.common.compose.widgets.GridStyleDropdownIconButton
import app.deckbox.common.compose.widgets.PokemonCardGrid
import app.deckbox.common.compose.widgets.SearchBar
import app.deckbox.common.compose.widgets.SearchBarHeight
import app.deckbox.common.compose.widgets.SearchEmptyView
import app.deckbox.common.screens.BrowseScreen
import app.deckbox.core.di.UiScope
import app.deckbox.core.settings.columnsForStyles
import app.deckbox.ui.filter.CardFilter
import app.deckbox.ui.filter.FilterState
import app.deckbox.ui.filter.FilterUiEvent
import app.deckbox.ui.filter.SearchBarWithFilter
import com.slack.circuit.codegen.annotations.CircuitInject
import deckbox.ui.browse.generated.resources.Res
import deckbox.ui.browse.generated.resources.browse_search_hint
import org.jetbrains.compose.resources.stringResource

@CircuitInject(BrowseScreen::class, UiScope::class)
@Composable
internal fun Browse(
  state: BrowseUiState,
  modifier: Modifier = Modifier,
) {
  Surface(
    modifier = modifier,
  ) {
    BoxWithConstraints(
      modifier = Modifier.fillMaxSize(),
      contentAlignment = Alignment.TopStart,
    ) {
      val focusManager = LocalFocusManager.current
      var filterState by remember { mutableStateOf(FilterState.HIDDEN) }
      PlatformBackHandler(enabled = filterState == FilterState.VISIBLE) {
        filterState = FilterState.HIDDEN
      }

      SearchBarWithFilter(
        filterState = filterState,
        isFilterEmpty = state.filterUiState.filter.isEmpty,
        onClose = { filterState = FilterState.HIDDEN },
        onClear = { state.filterUiState.eventSink(FilterUiEvent.ClearFilter) },
        searchBar = {
          SearchBar(
            initialValue = state.query,
            onQueryUpdated = { query ->
              state.eventSink(BrowseUiEvent.SearchUpdated(query))
            },
            onQueryCleared = {
              state.eventSink(BrowseUiEvent.SearchCleared)
            },
            leading = {
              if (state.isEditing) {
                IconButton(
                  onClick = { state.eventSink(BrowseUiEvent.NavigateBack) },
                ) {
                  Icon(
                    Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = null,
                  )
                }
              } else {
                Icon(
                  Icons.Rounded.Search,
                  contentDescription = null,
                )
              }
            },
            isLeadingButton = state.isEditing,
            placeholder = { Text(stringResource(Res.string.browse_search_hint)) },
            trailing = {
              IconButton(
                onClick = {
                  filterState = FilterState.VISIBLE
                  state.filterUiState.eventSink(FilterUiEvent.Opened)
                },
              ) {
                FilterIcon(
                  isEmpty = state.filterUiState.filter.isEmpty,
                )
              }
            },
            modifier = Modifier
              .windowInsetsPadding(WindowInsets.statusBars)
              .padding(horizontal = 16.dp)
              .zIndex(1f),
          )
        },
        filterTitle = { Text("Filter") },
        filterActions = {
          GridStyleDropdownIconButton(
            selected = state.cardGridStyle,
            onOptionClick = { newStyle -> state.eventSink(BrowseUiEvent.GridStyleChanged(newStyle)) },
          )
        },
        filter = {
          CardFilter(
            state = state.filterUiState,
          )
        },
        modifier = Modifier.zIndex(1f),
      )

      val gridState = rememberLazyGridState()
      val isScrolled by remember {
        derivedStateOf { gridState.firstVisibleItemIndex > 0 || gridState.firstVisibleItemScrollOffset > 0 }
      }
      LaunchedEffect(isScrolled) {
        if (isScrolled) {
          focusManager.clearFocus()
        }
      }

      val numColumns = state.cardGridStyle.columnsForStyles(isLarge = maxWidth > AdaptiveExpandedThreshold)
      PokemonCardGrid(
        cardPager = state.cardsPager,
        onClick = { card ->
          state.eventSink(BrowseUiEvent.CardClicked(card))
        },
        onLongClick = { card ->
          state.eventSink(BrowseUiEvent.CardLongClicked(card))
        },
        contentPadding = PaddingValues(
          start = 16.dp,
          end = 16.dp,
          top = 8.dp + SearchBarHeight / 2,
        ),
        emptyContent = {
          if (!state.query.isNullOrBlank() || !state.filterUiState.filter.isEmpty) {
            SearchEmptyView(
              query = state.query,
              modifier = Modifier.imePadding(),
            )
          } else {
            DefaultEmptyView()
          }
        },
        columns = numColumns,
        countSelector = { cardId ->
          val stack = state.countState?.get(cardId)
          stack?.let { CardCounts(it.count, it.collected) }
        },
        state = gridState,
        modifier = Modifier
          .windowInsetsPadding(WindowInsets.statusBars)
          .padding(top = 8.dp + SearchBarHeight / 2),
      )
    }
  }
}
