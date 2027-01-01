package app.deckbox.features.boosterpacks.ui.list

import DeckBoxRootAppBar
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
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.dp
import app.deckbox.common.compose.deckBoxSystemBars
import app.deckbox.common.compose.extensions.plus
import app.deckbox.common.compose.icons.rounded.NewBoosterPack
import app.deckbox.common.compose.navigation.DetailNavigation
import app.deckbox.common.compose.navigation.LocalDetailNavigation
import app.deckbox.common.compose.overlays.showBottomSheetScreen
import app.deckbox.common.compose.widgets.ContentLoadingSize
import app.deckbox.common.compose.widgets.ErrorView
import app.deckbox.common.compose.widgets.SortChip
import app.deckbox.common.compose.widgets.SpinningPokeballLoadingIndicator
import app.deckbox.core.coroutines.LoadState
import app.deckbox.core.di.UiScope
import app.deckbox.core.settings.SortOption
import app.deckbox.features.boosterpacks.api.screen.BoosterPackScreen
import app.deckbox.features.boosterpacks.api.user.BoosterPackSummary
import app.deckbox.features.boosterpacks.ui.list.BoosterPackUiEvent.AddToDeck
import app.deckbox.features.boosterpacks.ui.list.BoosterPackUiEvent.BoosterPackClick
import app.deckbox.features.boosterpacks.ui.list.BoosterPackUiEvent.ChangeSortOption
import app.deckbox.features.boosterpacks.ui.list.BoosterPackUiEvent.CreateNew
import app.deckbox.features.boosterpacks.ui.list.BoosterPackUiEvent.Delete
import app.deckbox.features.boosterpacks.ui.list.BoosterPackUiEvent.Duplicate
import app.deckbox.features.boosterpacks.ui.list.BoosterPackUiEvent.NewDeck
import app.deckbox.features.boosterpacks.ui.list.BoosterPackUiEvent.OpenAppSettings
import app.deckbox.features.boosterpacks.ui.list.BoosterPackUiEvent.Retry
import app.deckbox.features.boosterpacks.ui.list.composables.BoosterPackItem
import app.deckbox.features.boosterpacks.ui.list.composables.WelcomeTip
import app.deckbox.features.decks.api.screen.DeckPickerScreen
import com.slack.circuit.codegen.annotations.CircuitInject
import com.slack.circuit.overlay.LocalOverlayHost
import deckbox.features.boosterpacks.ui.generated.resources.Res
import deckbox.features.boosterpacks.ui.generated.resources.booster_packs_error_message
import deckbox.features.boosterpacks.ui.generated.resources.booster_packs_title_long
import deckbox.features.boosterpacks.ui.generated.resources.fab_action_new_booster_pack
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

@OptIn(ExperimentalMaterial3Api::class)
@CircuitInject(BoosterPackScreen::class, UiScope::class)
@Composable
fun BoosterPack(
  state: BoosterPackUiState,
  modifier: Modifier = Modifier,
) {
  val eventSink = state.eventSink

  val coroutineScope = rememberCoroutineScope()
  val lazyListState = rememberLazyListState()

  val detailNavigationState = LocalDetailNavigation.current
  val overlayHost = LocalOverlayHost.current

  val scrollBehavior = TopAppBarDefaults.enterAlwaysScrollBehavior()
  Scaffold(
    modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
    topBar = {
      if (detailNavigationState is DetailNavigation.None) {
        DeckBoxRootAppBar(
          title = stringResource(Res.string.booster_packs_title_long),
          actions = {
            IconButton(
              onClick = { eventSink(OpenAppSettings) },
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
          text = { Text(stringResource(Res.string.fab_action_new_booster_pack)) },
          // Always described: the button hides its text from screen readers
          icon = { Icon(Icons.Rounded.NewBoosterPack, stringResource(Res.string.fab_action_new_booster_pack)) },
          containerColor = MaterialTheme.colorScheme.secondaryContainer,
          expanded = isExpanded,
          onClick = { eventSink(CreateNew) },
        )
      }
    },
    contentWindowInsets = WindowInsets.deckBoxSystemBars.exclude(WindowInsets.navigationBars),
  ) { paddingValues ->
    state.packs.dataOrNull?.let { packs ->
      BoosterPackList(
        packs = packs,
        sortOption = state.sortOption,
        onChangeSortOption = { eventSink(ChangeSortOption(it)) },
        onClick = { eventSink(BoosterPackClick(it)) },
        onDelete = { eventSink(Delete(it)) },
        onDuplicate = { eventSink(Duplicate(it)) },
        onAddToDeck = { packId ->
          coroutineScope.launch {
            when (val result = overlayHost.showBottomSheetScreen(DeckPickerScreen(state.game))) {
              is DeckPickerScreen.Response.Deck -> eventSink(AddToDeck(result, packId))
              DeckPickerScreen.Response.NewDeck -> eventSink(NewDeck(packId))
              null -> Unit
            }
          }
        },
        contentPadding = paddingValues + PaddingValues(bottom = 88.dp),
        state = lazyListState,
      )
    }

    if (state.packs is LoadState.Loading) {
      Box(Modifier.fillMaxSize()) {
        SpinningPokeballLoadingIndicator(size = ContentLoadingSize)
      }
    } else if (state.packs is LoadState.Error) {
      ErrorView(
        message = stringResource(Res.string.booster_packs_error_message),
        onRetry = { eventSink(Retry) },
        modifier = Modifier.padding(paddingValues),
      )
    } else if (state.packs.dataOrNull.isNullOrEmpty()) {
      WelcomeTip(
        onNewClick = { eventSink(CreateNew) },
        modifier = Modifier.padding(paddingValues),
      )
    }
  }
}

@Composable
private fun BoosterPackList(
  packs: ImmutableList<BoosterPackSummary>,
  sortOption: SortOption,
  onChangeSortOption: (SortOption) -> Unit,
  onClick: (packId: String) -> Unit,
  onDelete: (packId: String) -> Unit,
  onDuplicate: (packId: String) -> Unit,
  onAddToDeck: (packId: String) -> Unit,
  contentPadding: PaddingValues,
  modifier: Modifier = Modifier,
  state: LazyListState = rememberLazyListState(),
) {
  LazyColumn(
    verticalArrangement = Arrangement.spacedBy(16.dp),
    contentPadding = contentPadding,
    modifier = modifier
      .padding(horizontal = 16.dp),
    state = state,
  ) {
    if (packs.isNotEmpty()) {
      item {
        Box(
          modifier = Modifier.fillParentMaxWidth(),
        ) {
          SortChip(
            value = sortOption,
            sortOptions = BoosterPackSortOptions,
            onValueChanged = onChangeSortOption,
            modifier = Modifier.align(Alignment.CenterEnd),
          )
        }
      }
    }
    items(
      items = packs,
      key = { it.boosterPack.id },
    ) { pack ->
      val packId = pack.boosterPack.id
      BoosterPackItem(
        pack = pack,
        onClick = { onClick(packId) },
        onDelete = { onDelete(packId) },
        onDuplicate = { onDuplicate(packId) },
        onAddToDeck = { onAddToDeck(packId) },
        interactionSource = state.interactionSource,
      )
    }
  }
}
