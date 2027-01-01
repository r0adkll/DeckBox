package app.deckbox.features.decks.api.ui.slices

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import app.deckbox.core.settings.DeckCardSlice
import app.deckbox.features.decks.api.ui.DeckCardState
import app.deckbox.features.decks.api.ui.events.DeckCardEvent

internal val SlicePaddingHorizontal = 16.dp
internal val SlicePaddingVertical = 8.dp

interface ComposeSlice {
  val config: DeckCardSlice

  @Composable
  fun ColumnScope.Content(state: DeckCardState, eventSink: (DeckCardEvent) -> Unit)
}
