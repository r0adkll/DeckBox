package app.deckbox.ui.expansions.list

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DensityLarge
import androidx.compose.material.icons.rounded.DensityMedium
import androidx.compose.material.icons.rounded.DensitySmall
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.dp
import app.deckbox.common.compose.widgets.LanguageScopeSwitch
import app.deckbox.common.compose.widgets.SearchBar
import app.deckbox.common.compose.widgets.SearchBarHeight
import app.deckbox.core.di.UiScope
import app.deckbox.core.settings.ExpansionCardStyle
import app.deckbox.expansions.screen.ExpansionsScreen
import app.deckbox.features.settings.api.GameSettings.Companion.ENGLISH
import app.deckbox.games.api.ui.GameScope
import app.deckbox.ui.expansions.list.ExpansionsUiEvent.ChangeCardStyle
import app.deckbox.ui.expansions.list.ExpansionsUiEvent.ExpansionClicked
import app.deckbox.ui.expansions.list.ExpansionsUiEvent.FavoritesClick
import app.deckbox.ui.expansions.list.ExpansionsUiEvent.LanguageChanged
import app.deckbox.ui.expansions.list.ExpansionsUiEvent.OpenDirectModeSettings
import app.deckbox.ui.expansions.list.ExpansionsUiEvent.Refresh
import app.deckbox.ui.expansions.list.ExpansionsUiEvent.Retry
import app.deckbox.ui.expansions.list.ExpansionsUiEvent.SearchCleared
import app.deckbox.ui.expansions.list.ExpansionsUiEvent.SearchUpdated
import app.deckbox.ui.expansions.list.composables.ExpansionsContent
import com.slack.circuit.codegen.annotations.CircuitInject
import deckbox.features.expansions.ui.generated.resources.Res
import deckbox.features.expansions.ui.generated.resources.expansion_search_hint
import org.jetbrains.compose.resources.stringResource

@CircuitInject(ExpansionsScreen::class, UiScope::class)
@Composable
internal fun Expansions(
  state: ExpansionsUiState,
  modifier: Modifier = Modifier,
) = GameScope(state.game) {
  Scaffold(
    topBar = { ExpansionsTopBar(state) },
    containerColor = MaterialTheme.colorScheme.surface,
    contentWindowInsets = WindowInsets(0),
    modifier = modifier,
  ) { paddingValues ->
    val focusManager = LocalFocusManager.current
    // Another list starts at the top, also when the language was changed on another screen
    val lazyListState = key(state.languageScope?.selected ?: ENGLISH) { rememberLazyListState() }
    val isScrolled by remember(lazyListState) {
      derivedStateOf { lazyListState.firstVisibleItemIndex > 0 || lazyListState.firstVisibleItemScrollOffset > 0 }
    }
    LaunchedEffect(isScrolled) {
      if (isScrolled) {
        focusManager.clearFocus()
      }
    }

    // Expansions scroll away behind the round search bar, but not behind the switch under it
    val overlap = if (state.languageScope == null) SearchBarHeight / 2 else 0.dp

    ExpansionsContent(
      state = lazyListState,
      query = state.query,
      groups = state.groups,
      retry = state.retry,
      catalog = state.catalog,
      collectedCards = state.collectedCards,
      style = state.expansionCardStyle,
      hasFavorites = state.hasFavorites,
      onClick = { state.eventSink(ExpansionClicked(it)) },
      onFavoritesClick = { state.eventSink(FavoritesClick) },
      onRetry = { state.eventSink(Retry) },
      onRefresh = { state.eventSink(Refresh) },
      onOpenSettings = { state.eventSink(OpenDirectModeSettings) },
      contentPadding = PaddingValues(
        start = 16.dp,
        end = 16.dp,
        top = 16.dp + overlap,
      ),
      modifier = Modifier.padding(top = paddingValues.calculateTopPadding() - overlap),
    )
  }
}

@Composable
private fun ExpansionsTopBar(state: ExpansionsUiState) {
  Column(
    Modifier
      .windowInsetsPadding(WindowInsets.statusBars)
      .padding(horizontal = 16.dp),
  ) {
    SearchBar(
      initialValue = state.query,
      onQueryUpdated = { query ->
        state.eventSink(SearchUpdated(query))
      },
      onQueryCleared = {
        state.eventSink(SearchCleared)
      },
      leading = {
        Icon(
          Icons.Rounded.Search,
          contentDescription = null,
        )
      },
      placeholder = { Text(stringResource(Res.string.expansion_search_hint)) },
      trailing = {
        IconButton(
          onClick = {
            val nextCardStyleOrdinal = (state.expansionCardStyle.ordinal + 1) % ExpansionCardStyle.values().size
            state.eventSink(ChangeCardStyle(ExpansionCardStyle.values()[nextCardStyleOrdinal]))
          },
        ) {
          val icon = when (state.expansionCardStyle) {
            ExpansionCardStyle.Large -> Icons.Rounded.DensityLarge
            ExpansionCardStyle.Small -> Icons.Rounded.DensityMedium
            ExpansionCardStyle.Compact -> Icons.Rounded.DensitySmall
          }
          Icon(icon, contentDescription = "Change expansion card style")
        }
      },
    )
    state.languageScope?.let { scope ->
      LanguageScopeSwitch(
        scope = scope,
        onLanguageChange = { state.eventSink(LanguageChanged(it)) },
        modifier = Modifier.padding(top = 8.dp),
      )
    }
  }
}
