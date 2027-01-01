package app.deckbox.ui.decks.list

import DeckBoxRootAppBar
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.exclude
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import app.deckbox.common.compose.deckBoxSystemBars
import app.deckbox.common.compose.extensions.plus
import app.deckbox.common.compose.icons.rounded.Import
import app.deckbox.common.compose.icons.rounded.NewDeck
import app.deckbox.common.compose.navigation.DetailNavigation
import app.deckbox.common.compose.navigation.LocalDetailNavigation
import app.deckbox.common.compose.widgets.ContentLoadingSize
import app.deckbox.common.compose.widgets.DropdownHeaderText
import app.deckbox.common.compose.widgets.DropdownIconButton
import app.deckbox.common.compose.widgets.ErrorView
import app.deckbox.common.compose.widgets.SpinningPokeballLoadingIndicator
import app.deckbox.core.di.UiScope
import app.deckbox.core.settings.DeckCardConfig
import app.deckbox.core.settings.SortOption
import app.deckbox.features.decks.api.screen.DecksScreen
import app.deckbox.features.decks.api.ui.DeckCard
import app.deckbox.features.decks.api.ui.DeckCardState
import app.deckbox.features.decks.api.ui.DeckExportOption
import app.deckbox.features.decks.api.ui.events.DeckCardEvent
import app.deckbox.features.decks.api.user.DeckSummary
import app.deckbox.games.api.DeckFormat
import app.deckbox.games.api.Label
import app.deckbox.games.api.ui.GameScope
import app.deckbox.games.api.ui.LocalGameUi
import app.deckbox.ui.decks.list.composables.FilterBar
import app.deckbox.ui.decks.list.composables.TextExportWarning
import app.deckbox.ui.decks.list.composables.WelcomeTips
import com.slack.circuit.codegen.annotations.CircuitInject
import deckbox.features.decks.ui.generated.resources.Res
import deckbox.features.decks.ui.generated.resources.decks
import deckbox.features.decks.ui.generated.resources.decks_error_message
import deckbox.features.decks.ui.generated.resources.fab_action_new_deck_button
import deckbox.features.decks.ui.generated.resources.import_deck_menu_header
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableMap
import org.jetbrains.compose.resources.stringResource

@OptIn(ExperimentalMaterial3Api::class)
@CircuitInject(DecksScreen::class, UiScope::class)
@Composable
internal fun Decks(
  state: DecksUiState,
  modifier: Modifier = Modifier,
) = GameScope(state.game) {
  val eventSink = state.eventSink
  val lazyListState = rememberLazyListState()

  val detailNavigationState = LocalDetailNavigation.current
  val scrollBehavior = TopAppBarDefaults.enterAlwaysScrollBehavior()
  Scaffold(
    modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
    topBar = {
      if (detailNavigationState is DetailNavigation.None) {
        DeckBoxRootAppBar(
          title = stringResource(Res.string.decks),
          actions = {
            DropdownIconButton(
              options = DeckImportOptions.entries,
              offset = DpOffset(0.dp, (-56).dp),
              onOptionClick = { option ->
                when (option) {
                  DeckImportOptions.Text -> eventSink(DecksUiEvent.ImportDeck)
                }
              },
              optionIcon = { option ->
                Icon(
                  when (option) {
                    DeckImportOptions.Text -> Icons.Rounded.TextFields
                  },
                  contentDescription = option.text(),
                )
              },
              optionText = { Text(it.text()) },
              title = {
                DropdownHeaderText(
                  text = stringResource(Res.string.import_deck_menu_header),
                )
              },
              icon = {
                Icon(Icons.Rounded.Import, contentDescription = null)
              },
            )

            IconButton(
              onClick = { eventSink(DecksUiEvent.OpenAppSettings) },
            ) {
              Icon(Icons.Rounded.Settings, contentDescription = null)
            }
          },
          scrollBehavior = scrollBehavior,
        )
      }
    },
    floatingActionButton = {
      if (detailNavigationState is DetailNavigation.None) {
        val isExpanded by remember {
          derivedStateOf {
            lazyListState.firstVisibleItemIndex == 0
          }
        }
        ExtendedFloatingActionButton(
          text = { Text(stringResource(Res.string.fab_action_new_deck_button)) },
          // Always described: the button hides its text from screen readers
          icon = { Icon(Icons.Rounded.NewDeck, stringResource(Res.string.fab_action_new_deck_button)) },
          expanded = isExpanded,
          onClick = { eventSink(DecksUiEvent.CreateNewDeck) },
        )
      }
    },
    contentWindowInsets = WindowInsets.deckBoxSystemBars.exclude(WindowInsets.navigationBars),
  ) { paddingValues ->
    DeckList(
      decks = state.decks,
      formatTags = state.formatTags,
      deckCardConfig = state.deckCardConfig,
      sortOption = state.deckSortOrder,
      onChangeSortOption = {
        eventSink(DecksUiEvent.ChangeSortOrder(it))
      },
      onDeckEvent = { deckId, event ->
        eventSink(DecksUiEvent.CardEvent(deckId, event))
      },
      onDecksShown = { eventSink(DecksUiEvent.DecksShown(it)) },
      contentPadding = paddingValues + PaddingValues(bottom = 88.dp),
      state = lazyListState,
    )

    if (state.isLoading) {
      Box(Modifier.fillMaxSize()) {
        SpinningPokeballLoadingIndicator(size = ContentLoadingSize)
      }
    } else if (state.isFailed) {
      ErrorView(
        message = stringResource(Res.string.decks_error_message),
        onRetry = { eventSink(DecksUiEvent.Retry) },
        modifier = Modifier.padding(paddingValues),
      )
    } else if (state.decks.isEmpty()) {
      WelcomeTips(
        onNewDeckClick = { eventSink(DecksUiEvent.CreateNewDeck) },
        onImportDeckClick = { eventSink(DecksUiEvent.ImportDeck) },
        modifier = Modifier.padding(paddingValues),
      )
    }
  }

  if (state.isTextExportWarningShown) {
    TextExportWarning(
      onConfirm = { eventSink(DecksUiEvent.ConfirmTextExport) },
      onDismiss = { eventSink(DecksUiEvent.DismissTextExport) },
    )
  }
}

/** There is no picture of a deck without cards. */
private fun exportOptions(summary: DeckSummary): List<DeckExportOption> =
  if (summary.cardCount > 0) DeckExportOption.entries else listOf(DeckExportOption.Text)

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DeckList(
  decks: ImmutableList<DeckSummary>,
  formatTags: ImmutableMap<String, DeckFormat>,
  deckCardConfig: DeckCardConfig,
  sortOption: SortOption,
  onChangeSortOption: (SortOption) -> Unit,
  onDeckEvent: (deckId: String, DeckCardEvent) -> Unit,
  onDecksShown: (deckIds: Set<String>) -> Unit,
  contentPadding: PaddingValues,
  modifier: Modifier = Modifier,
  state: LazyListState = rememberLazyListState(),
) {
  val currentOnDecksShown by rememberUpdatedState(onDecksShown)
  LaunchedEffect(state) {
    // Only a deck has a String for a key
    snapshotFlow { state.layoutInfo.visibleItemsInfo.mapNotNullTo(mutableSetOf()) { it.key as? String } }
      .collect { currentOnDecksShown(it) }
  }

  LazyColumn(
    verticalArrangement = Arrangement.spacedBy(16.dp),
    contentPadding = contentPadding,
    modifier = modifier
      .padding(horizontal = 16.dp),
    state = state,
  ) {
    if (decks.isNotEmpty()) {
      item {
        FilterBar(
          option = sortOption,
          onOptionClick = onChangeSortOption,
        )
      }
    }

    items(
      items = decks,
      key = { it.deck.id },
    ) { summary ->
      DeckCard(
        state = DeckCardState(
          summary = summary,
          formatTag = formatTags[summary.deck.id]?.let { LocalGameUi.current.label(Label(it.labelKey)) },
          exportOptions = exportOptions(summary),
        ),
        config = deckCardConfig,
        onEvent = { event -> onDeckEvent(summary.deck.id, event) },
        interactionSource = state.interactionSource,
        // Animate placement only, animateItem() also fades by default
        modifier = Modifier.animateItem(fadeInSpec = null, fadeOutSpec = null),
      )
    }
  }
}
