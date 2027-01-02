package app.deckbox.ui.expansions.detail

import DeckBoxAppBar
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.exclude
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EditOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.material3.contentColorFor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.dp
import app.deckbox.common.compose.PlatformBackHandler
import app.deckbox.common.compose.deckBoxSystemBars
import app.deckbox.common.compose.icons.rounded.EditSquare
import app.deckbox.common.compose.overlays.showBottomSheetScreen
import app.deckbox.common.compose.widgets.CardCornerRadius
import app.deckbox.common.compose.widgets.CardGrid
import app.deckbox.common.compose.widgets.CardTile
import app.deckbox.common.compose.widgets.CardsErrorView
import app.deckbox.common.compose.widgets.CatalogErrorView
import app.deckbox.common.compose.widgets.CollectionBar
import app.deckbox.common.compose.widgets.ContentLoadingSize
import app.deckbox.common.compose.widgets.DefaultEmptyView
import app.deckbox.common.compose.widgets.DismissableSnackbarHost
import app.deckbox.common.compose.widgets.FilterIcon
import app.deckbox.common.compose.widgets.GridStyleDropdownIconButton
import app.deckbox.common.compose.widgets.PokeballLoadingIndicator
import app.deckbox.common.compose.widgets.RetryOnceUnblocked
import app.deckbox.common.compose.widgets.hasFirstPageFailed
import app.deckbox.common.compose.widgets.isFirstPageLoading
import app.deckbox.common.compose.widgets.laterPageError
import app.deckbox.common.compose.widgets.printedText
import app.deckbox.common.compose.widgets.refreshOffer
import app.deckbox.common.compose.widgets.rememberRetainedPagingItems
import app.deckbox.core.cards.Card
import app.deckbox.core.cards.Expansion
import app.deckbox.core.coroutines.LoadState
import app.deckbox.core.di.UiScope
import app.deckbox.core.settings.columnsForStyles
import app.deckbox.expansions.screen.ExpansionDetailScreen
import app.deckbox.features.collection.api.screen.CardCollectionEditorScreen
import app.deckbox.games.api.ui.GameScope
import app.deckbox.ui.expansions.ExpansionName
import app.deckbox.ui.expansions.progressText
import app.deckbox.ui.expansions.progressTotal
import app.deckbox.ui.filter.sheet.FilterSheet
import app.deckbox.ui.filter.sheet.FilterUiEvent
import app.deckbox.ui.filter.sheet.FixedFilterChip
import com.slack.circuit.codegen.annotations.CircuitInject
import com.slack.circuit.overlay.LocalOverlayHost
import deckbox.features.expansions.ui.generated.resources.Res
import deckbox.features.expansions.ui.generated.resources.collection_edit
import deckbox.features.expansions.ui.generated.resources.collection_edit_done
import deckbox.features.expansions.ui.generated.resources.collection_editing_title
import deckbox.features.expansions.ui.generated.resources.expansion_error_message
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

@OptIn(ExperimentalMaterial3Api::class)
@CircuitInject(ExpansionDetailScreen::class, UiScope::class)
@Composable
internal fun ExpansionDetail(
  state: ExpansionDetailUiState,
  modifier: Modifier = Modifier,
) = GameScope(state.game) {
  var isEditing by rememberSaveable { mutableStateOf(false) }
  PlatformBackHandler(enabled = isEditing) { isEditing = false }

  val snackbarHostState = remember { SnackbarHostState() }
  val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
  val expansion = state.expansion

  Scaffold(
    topBar = {
      ExpansionDetailTopBar(
        state = state,
        isEditing = isEditing,
        onEditingChange = { isEditing = it },
        scrollBehavior = scrollBehavior,
      )
    },
    snackbarHost = { DismissableSnackbarHost(snackbarHostState) },
    modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
    contentWindowInsets = WindowInsets.deckBoxSystemBars.exclude(WindowInsets.navigationBars),
  ) { paddingValues ->
    when (expansion) {
      LoadState.Loading -> Loading(Modifier.padding(paddingValues))
      LoadState.Error -> CatalogErrorView(
        status = state.catalog,
        message = stringResource(Res.string.expansion_error_message),
        onRetry = { state.eventSink(ExpansionDetailUiEvent.Retry) },
        onOpenSettings = { state.eventSink(ExpansionDetailUiEvent.OpenDirectModeSettings) },
        modifier = Modifier.padding(paddingValues),
        retry = state.retry,
      )
      is LoadState.Loaded -> ExpansionCards(
        expansion = expansion.data,
        state = state,
        isEditing = isEditing,
        contentPadding = paddingValues,
      )
    }
  }

  if (state.filterUiState != null && expansion is LoadState.Loaded) {
    FilterSheet(
      state = state.filterUiState,
      snackbarHostState = snackbarHostState,
      fixedFilter = { FixedFilterChip(printedText(expansion.data.name, expansion.data.language)) },
    )
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ExpansionDetailTopBar(
  state: ExpansionDetailUiState,
  isEditing: Boolean,
  onEditingChange: (Boolean) -> Unit,
  scrollBehavior: TopAppBarScrollBehavior,
) {
  val isLoaded = state.expansion is LoadState.Loaded
  DeckBoxAppBar(
    title = {
      if (isEditing) {
        Text(stringResource(Res.string.collection_editing_title))
      } else {
        state.expansion.dataOrNull?.let { Column { ExpansionName(it, englishMaxLines = 1) } }
      }
    },
    colors = if (isEditing) {
      TopAppBarDefaults.topAppBarColors(
        containerColor = MaterialTheme.colorScheme.secondaryContainer,
        scrolledContainerColor = MaterialTheme.colorScheme.secondaryContainer,
      )
    } else {
      TopAppBarDefaults.topAppBarColors()
    },
    navigationIcon = {
      if (isEditing) {
        IconButton(onClick = { onEditingChange(false) }) {
          Icon(Icons.Rounded.Close, contentDescription = null)
        }
      } else {
        IconButton(onClick = { state.eventSink(ExpansionDetailUiEvent.NavigateBack) }) {
          Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null)
        }
      }
    },
    actions = {
      if (isLoaded) {
        IconButton(onClick = { onEditingChange(!isEditing) }) {
          Icon(
            if (isEditing) Icons.Rounded.EditOff else Icons.Rounded.Edit,
            contentDescription = stringResource(
              if (isEditing) Res.string.collection_edit_done else Res.string.collection_edit,
            ),
          )
        }
        GridStyleDropdownIconButton(
          selected = state.cardGridStyle,
          onOptionClick = { style -> state.eventSink(ExpansionDetailUiEvent.ChangeGridStyle(style)) },
        )
        if (state.filterUiState != null) {
          IconButton(onClick = { state.filterUiState.eventSink(FilterUiEvent.Open) }) {
            FilterIcon(isEmpty = state.filterUiState.applied.selections.isEmpty())
          }
        }
      }
    },
    scrollBehavior = scrollBehavior,
  )
}

@Composable
private fun ExpansionCards(
  expansion: Expansion,
  state: ExpansionDetailUiState,
  isEditing: Boolean,
  contentPadding: PaddingValues,
) {
  val coroutineScope = rememberCoroutineScope()
  val overlayHost = LocalOverlayHost.current

  val cards = rememberRetainedPagingItems(state.cards)
  val isFirstPageLoading = cards.isFirstPageLoading
  val onOpenSettings = { state.eventSink(ExpansionDetailUiEvent.OpenDirectModeSettings) }
  RetryOnceUnblocked(cards, state.catalog)
  // Other cards start at the top
  val gridState = key(state.filterUiState?.applied) { rememberLazyGridState() }

  CardGrid(
    cards = cards,
    onClick = { card -> state.eventSink(ExpansionDetailUiEvent.CardSelected(card)) },
    state = gridState,
    columns = state.cardGridStyle.columnsForStyles(),
    contentPadding = contentPadding,
    headerContent = {
      refreshOffer(cards, state.catalog, onOpenSettings)
      // The loading grid would be drawn over it. A grid with only a header would also lose its restored position
      if (!isFirstPageLoading) {
        item(key = "DetailHeader", span = { GridItemSpan(maxLineSpan) }) {
          DetailHeader(expansion, state.collectedCards)
        }
      }
    },
    footerContent = { laterPageError(cards, state.catalog, onOpenSettings) },
    emptyContent = {
      if (cards.hasFirstPageFailed) {
        CardsErrorView(cards, state.catalog, onOpenSettings)
      } else {
        DefaultEmptyView()
      }
    },
    itemContent = { card ->
      EditableCardTile(
        card = card,
        collected = state.collected[card.key],
        isEditing = isEditing,
        onOpen = { state.eventSink(ExpansionDetailUiEvent.CardSelected(card)) },
        onEdit = {
          coroutineScope.launch {
            overlayHost.showBottomSheetScreen(CardCollectionEditorScreen(card.key), skipHalfExpanded = true)
          }
        },
      )
    },
    modifier = Modifier.padding(horizontal = 16.dp),
  )
}

@Composable
private fun DetailHeader(
  expansion: Expansion,
  collectedCards: Int,
  modifier: Modifier = Modifier,
) {
  Column(modifier.fillMaxWidth().padding(bottom = 8.dp)) {
    Text(
      text = expansion.progressText(collectedCards),
      style = MaterialTheme.typography.labelMedium,
      modifier = Modifier.align(Alignment.End),
    )
    expansion.progressTotal?.let { total ->
      CollectionBar(
        count = collectedCards,
        total = total,
        backgroundColor = MaterialTheme.colorScheme.surfaceContainer,
      )
    }
  }
}

/** A tap opens the card and a long press its collection editor. While editing it is the other way around. */
@Composable
private fun EditableCardTile(
  card: Card,
  collected: Int?,
  isEditing: Boolean,
  onOpen: () -> Unit,
  onEdit: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Box(modifier.clip(RoundedCornerShape(CardCornerRadius))) {
    val overlayColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = .5f)
    CardTile(
      card = card,
      onClick = if (isEditing) onEdit else onOpen,
      onLongClick = if (isEditing) onOpen else onEdit,
      collected = collected,
      modifier = Modifier.drawWithContent {
        drawContent()
        if (isEditing) {
          drawRect(overlayColor)
        }
      },
    )

    if (isEditing) {
      Icon(
        Icons.Rounded.EditSquare,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.contentColorFor(MaterialTheme.colorScheme.secondaryContainer),
        modifier = Modifier
          .background(
            color = MaterialTheme.colorScheme.secondaryContainer,
            shape = RoundedCornerShape(
              topEnd = CardCornerRadius,
              bottomStart = CardCornerRadius,
            ),
          )
          .padding(8.dp)
          .size(20.dp)
          .align(Alignment.TopEnd),
      )
    }
  }
}

@Composable
private fun Loading(modifier: Modifier = Modifier) {
  Box(
    modifier = modifier.fillMaxSize(),
    contentAlignment = Alignment.Center,
  ) {
    PokeballLoadingIndicator(
      size = ContentLoadingSize,
    )
  }
}
