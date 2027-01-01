package app.deckbox.features.decks.api.ui.slices

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import app.deckbox.core.settings.DeckCardSlice
import app.deckbox.features.decks.api.ui.DeckCardState
import app.deckbox.features.decks.api.ui.events.DeckCardEvent

class DescriptionSlice : ComposeSlice {
  override val config: DeckCardSlice = DeckCardSlice.Description

  @Composable
  override fun ColumnScope.Content(
    state: DeckCardState,
    eventSink: (DeckCardEvent) -> Unit,
  ) {
    val description = state.summary.deck.description ?: return

    Text(
      text = description,
      style = MaterialTheme.typography.bodyMedium,
      maxLines = 2,
      overflow = TextOverflow.Ellipsis,
      modifier = Modifier
        .fillMaxWidth()
        .padding(
          horizontal = SlicePaddingHorizontal,
          vertical = SlicePaddingVertical,
        ),
    )
  }
}
