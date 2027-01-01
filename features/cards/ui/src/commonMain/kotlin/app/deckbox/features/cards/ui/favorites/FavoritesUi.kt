package app.deckbox.features.cards.ui.favorites

import DeckBoxAppBar
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.exclude
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.dp
import app.deckbox.common.compose.deckBoxSystemBars
import app.deckbox.common.compose.overlays.showBottomSheetScreen
import app.deckbox.common.compose.widgets.CardGrid
import app.deckbox.common.compose.widgets.CardTile
import app.deckbox.core.di.UiScope
import app.deckbox.core.settings.columnsForStyles
import app.deckbox.features.cards.api.screen.FavoritesScreen
import app.deckbox.features.collection.api.screen.CardCollectionEditorScreen
import com.slack.circuit.codegen.annotations.CircuitInject
import com.slack.circuit.overlay.LocalOverlayHost
import deckbox.features.cards.ui.generated.resources.Res
import deckbox.features.cards.ui.generated.resources.favorites_title
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

@OptIn(ExperimentalMaterial3Api::class)
@CircuitInject(FavoritesScreen::class, UiScope::class)
@Composable
internal fun Favorites(
  state: FavoritesUiState,
  modifier: Modifier = Modifier,
) {
  val coroutineScope = rememberCoroutineScope()
  val overlayHost = LocalOverlayHost.current
  val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

  Scaffold(
    topBar = {
      DeckBoxAppBar(
        title = stringResource(Res.string.favorites_title),
        navigationIcon = {
          IconButton(onClick = { state.eventSink(FavoritesUiEvent.NavigateBack) }) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null)
          }
        },
        scrollBehavior = scrollBehavior,
      )
    },
    modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
    contentWindowInsets = WindowInsets.deckBoxSystemBars.exclude(WindowInsets.navigationBars),
  ) { paddingValues ->
    CardGrid(
      cards = state.cards,
      onClick = { card -> state.eventSink(FavoritesUiEvent.CardClick(card)) },
      columns = state.cardGridStyle.columnsForStyles(),
      contentPadding = paddingValues,
      itemContent = { card ->
        CardTile(
          card = card,
          onClick = { state.eventSink(FavoritesUiEvent.CardClick(card)) },
          onLongClick = {
            coroutineScope.launch {
              overlayHost.showBottomSheetScreen(CardCollectionEditorScreen(card.key), skipHalfExpanded = true)
            }
          },
          collected = state.collected[card.key],
          // Favorites are of every language
          showLanguage = true,
        )
      },
      modifier = Modifier.padding(horizontal = 16.dp),
    )
  }
}
