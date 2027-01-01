package app.deckbox.ui.expansions.list.composables

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.deckbox.common.compose.widgets.ContentLoadingSize
import app.deckbox.common.compose.widgets.SearchEmptyView
import app.deckbox.common.compose.widgets.SpinningPokeballLoadingIndicator
import app.deckbox.core.cards.Expansion
import app.deckbox.core.cards.ExpansionKey
import app.deckbox.core.coroutines.LoadState
import app.deckbox.core.settings.ExpansionCardStyle
import app.deckbox.games.api.ExpansionGroup
import app.deckbox.games.api.ui.LocalGameUi
import app.deckbox.ui.expansions.ErrorView
import deckbox.features.expansions.ui.generated.resources.Res
import deckbox.features.expansions.ui.generated.resources.expansions_error_message
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun ExpansionsContent(
  query: String?,
  groups: LoadState<out List<ExpansionGroup>>,
  collectedCards: Map<ExpansionKey, Int>,
  hasFavorites: Boolean,
  style: ExpansionCardStyle,
  onClick: (Expansion) -> Unit,
  onFavoritesClick: () -> Unit,
  onRetry: () -> Unit,
  modifier: Modifier = Modifier,
  state: LazyListState = rememberLazyListState(),
  contentPadding: PaddingValues = PaddingValues(),
) {
  when (groups) {
    LoadState.Loading, LoadState.Error -> Column(modifier.padding(contentPadding)) {
      // They are stored apart from the catalog, so they open without it
      if (hasFavorites) {
        FavoritesCard(onClick = onFavoritesClick)
      }
      if (groups == LoadState.Loading) {
        LoadingContent()
      } else {
        ErrorView(stringResource(Res.string.expansions_error_message), onRetry)
      }
    }
    is LoadState.Loaded -> if (groups.data.isEmpty()) {
      SearchEmptyView(
        query = query,
      )
    } else {
      ExpansionsContent(
        state = state,
        groups = groups.data,
        collectedCards = collectedCards,
        hasFavorites = hasFavorites,
        style = style,
        onClick = onClick,
        onFavoritesClick = onFavoritesClick,
        modifier = modifier,
        contentPadding = contentPadding,
      )
    }
  }
}

@Composable
private fun LoadingContent(
  modifier: Modifier = Modifier,
) {
  Box(
    modifier = modifier.fillMaxSize(),
    contentAlignment = Alignment.Center,
  ) {
    SpinningPokeballLoadingIndicator(
      size = ContentLoadingSize,
    )
  }
}

@Composable
private fun ExpansionsContent(
  groups: List<ExpansionGroup>,
  collectedCards: Map<ExpansionKey, Int>,
  hasFavorites: Boolean,
  style: ExpansionCardStyle,
  onClick: (Expansion) -> Unit,
  onFavoritesClick: () -> Unit,
  modifier: Modifier = Modifier,
  state: LazyListState = rememberLazyListState(),
  contentPadding: PaddingValues = PaddingValues(),
) {
  LazyColumn(
    state = state,
    modifier = modifier,
    contentPadding = contentPadding,
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    if (hasFavorites) {
      item {
        FavoritesCard(
          onClick = onFavoritesClick,
        )
      }
    }

    groups.forEach { group ->
      item {
        Text(
          text = LocalGameUi.current.label(group.label),
          style = MaterialTheme.typography.labelLarge,
          modifier = Modifier.padding(vertical = 8.dp),
        )
      }

      // A string, because Android cannot save an `ExpansionKey` in a `Bundle`
      items(group.expansions, key = { it.key.value }) { expansion ->
        val collected = collectedCards[expansion.key] ?: 0
        when (style) {
          ExpansionCardStyle.Large -> LargeExpansionCard(expansion, collected, onClick = { onClick(expansion) })
          ExpansionCardStyle.Small -> SmallExpansionCard(expansion, collected, onClick = { onClick(expansion) })
          ExpansionCardStyle.Compact -> CompactExpansionCard(expansion, collected, onClick = { onClick(expansion) })
        }
      }
    }
  }
}
