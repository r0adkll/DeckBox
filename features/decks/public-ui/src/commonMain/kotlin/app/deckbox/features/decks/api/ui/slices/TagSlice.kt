package app.deckbox.features.decks.api.ui.slices

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.deckbox.common.compose.widgets.Tag
import app.deckbox.common.compose.widgets.TagGroup
import app.deckbox.common.compose.widgets.TagStyle
import app.deckbox.core.settings.DeckCardSlice
import app.deckbox.features.decks.api.ui.DeckCardState
import app.deckbox.features.decks.api.ui.events.DeckCardEvent

class TagSlice : ComposeSlice {
  override val config: DeckCardSlice = DeckCardSlice.Tags

  @Composable
  override fun ColumnScope.Content(
    state: DeckCardState,
    eventSink: (DeckCardEvent) -> Unit,
  ) {
    val tags = listOfNotNull(state.formatTag?.let { Tag(it) }) +
      state.summary.deck.tags.map { Tag(it, TagStyle.Outline) }

    // If we have no flags to render, then don't
    if (tags.isEmpty()) return

    TagGroup(
      tags = tags,
      modifier = Modifier
        .fillMaxWidth()
        .padding(
          start = 16.dp,
          end = 16.dp,
          top = 0.dp,
          bottom = 8.dp,
        ),
    )
  }
}
