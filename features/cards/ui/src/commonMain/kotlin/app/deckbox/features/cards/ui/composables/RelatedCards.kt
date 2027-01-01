package app.deckbox.features.cards.ui.composables

import Psyduck
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.paging.LoadState as PagingLoadState
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.itemKey
import app.deckbox.common.compose.icons.Charmander
import app.deckbox.common.compose.icons.DeckBoxIcons
import app.deckbox.common.compose.widgets.CardTile
import app.deckbox.common.compose.widgets.SpinningPokeballLoadingIndicator
import app.deckbox.core.cards.Card
import app.deckbox.features.cards.ui.RelatedRow
import deckbox.features.cards.ui.generated.resources.Res
import deckbox.features.cards.ui.generated.resources.related_cards_empty_label
import deckbox.features.cards.ui.generated.resources.related_cards_error_label
import deckbox.features.cards.ui.generated.resources.related_cards_load
import deckbox.features.cards.ui.generated.resources.related_cards_load_failed
import deckbox.features.cards.ui.generated.resources.related_cards_loading
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

private val DefaultCardHeight = 200.dp

/** A row of cards that load as the user scrolls. It says so when there are none, or when they fail to load. */
@Composable
internal fun RelatedCards(
  cards: LazyPagingItems<Card>,
  title: String,
  onCardClick: (Card) -> Unit,
  modifier: Modifier = Modifier,
) {
  Column(
    modifier = modifier,
  ) {
    RowTitle(title)
    Spacer(Modifier.height(16.dp))
    if (cards.itemCount > 0) {
      LazyRow(
        modifier = Modifier
          .fillMaxWidth()
          .height(DefaultCardHeight),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(horizontal = 16.dp),
      ) {
        items(
          count = cards.itemCount,
          // A string, because Android saves the keys in a Bundle
          key = cards.itemKey { it.key.value },
        ) { index ->
          val card = cards[index]
          CardTile(
            card = card,
            onClick = { card?.let(onCardClick) },
            modifier = Modifier.fillMaxHeight(),
          )
        }
      }
    } else {
      when (cards.loadState.refresh) {
        is PagingLoadState.Loading -> PlaceholderBox { SpinningPokeballLoadingIndicator() }
        is PagingLoadState.Error -> ErrorBox(stringResource(Res.string.related_cards_error_label))
        is PagingLoadState.NotLoading -> PlaceholderBox {
          Empty(
            image = DeckBoxIcons.Charmander,
            label = stringResource(Res.string.related_cards_empty_label),
          )
        }
      }
    }
  }
}

/**
 * The title of a row that is not stored, with a button under it that loads it and names the cost. Design 0006,
 * amendment 4, A8.
 */
@Composable
internal fun RelatedCardsOffer(
  offer: RelatedRow.NotLoaded,
  title: String,
  onLoad: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Column(
    modifier = modifier,
  ) {
    RowTitle(title)
    Column(Modifier.padding(horizontal = 16.dp)) {
      if (offer.isLoading) {
        // As high as the button it takes the place of, so that what is below does not move
        Row(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.heightIn(min = 48.dp),
        ) {
          CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
          Text(
            text = stringResource(Res.string.related_cards_loading),
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
          )
        }
      } else {
        OutlinedButton(
          onClick = onLoad,
          // The default is too faint to read
          colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.primary),
        ) {
          Text(pluralStringResource(Res.plurals.related_cards_load, offer.credits, offer.credits))
        }
        if (offer.hasFailed) {
          Text(
            text = stringResource(Res.string.related_cards_load_failed),
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
          )
        }
      }
    }
  }
}

@Composable
private fun RowTitle(title: String) {
  Text(
    text = title,
    style = MaterialTheme.typography.labelLarge,
    modifier = Modifier.padding(horizontal = 16.dp),
  )
}

@Composable
internal fun ErrorBox(label: String, modifier: Modifier = Modifier) {
  PlaceholderBox(modifier) { Empty(image = DeckBoxIcons.Psyduck, label = label) }
}

@Composable
private fun PlaceholderBox(
  modifier: Modifier = Modifier,
  content: @Composable BoxScope.() -> Unit,
) {
  Card(
    modifier = modifier
      .padding(horizontal = 16.dp)
      .fillMaxWidth()
      .height(DefaultCardHeight),
  ) {
    Box(
      modifier = Modifier.fillMaxSize(),
      contentAlignment = Alignment.Center,
      content = content,
    )
  }
}

@Composable
private fun Empty(
  image: ImageVector,
  label: String,
  modifier: Modifier = Modifier,
) {
  Column(
    modifier = modifier,
    verticalArrangement = Arrangement.Center,
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Image(
      image,
      contentDescription = null,
      modifier = Modifier.size(56.dp),
    )

    Spacer(Modifier.height(8.dp))

    Text(
      text = label,
      style = MaterialTheme.typography.bodyLarge,
      textAlign = TextAlign.Center,
    )
  }
}
