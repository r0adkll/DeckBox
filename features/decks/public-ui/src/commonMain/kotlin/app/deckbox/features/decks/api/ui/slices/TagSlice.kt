package app.deckbox.features.decks.api.ui.slices

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.deckbox.common.compose.widgets.Tag
import app.deckbox.common.compose.widgets.TagGroup
import app.deckbox.common.compose.widgets.TagStyle
import app.deckbox.core.model.Deck
import app.deckbox.core.model.Legality
import app.deckbox.core.settings.DeckCardSlice
import app.deckbox.features.decks.api.ui.events.DeckCardEvent
import deckbox.features.decks.public_ui.generated.resources.Res
import deckbox.features.decks.public_ui.generated.resources.expanded_legality
import deckbox.features.decks.public_ui.generated.resources.standard_legality
import deckbox.features.decks.public_ui.generated.resources.unlimited_legality
import org.jetbrains.compose.resources.stringResource

class TagSlice : ComposeSlice {
  override val config: DeckCardSlice = DeckCardSlice.Tags

  @Composable
  override fun ColumnScope.Content(
    deck: Deck,
    eventSink: (DeckCardEvent) -> Unit,
  ) {
    val standardLegality = stringResource(Res.string.standard_legality)
    val expandedLegality = stringResource(Res.string.expanded_legality)
    val unlimitedLegality = stringResource(Res.string.unlimited_legality)
    val tags = remember {
      buildList {
        if (deck.legalities.standard == Legality.LEGAL) {
          add(Tag(standardLegality))
        } else if (deck.legalities.expanded == Legality.LEGAL) {
          add(Tag(expandedLegality))
        } else if (deck.legalities.unlimited == Legality.LEGAL) {
          add(Tag(unlimitedLegality))
        }
        addAll(deck.tags.map { Tag(it, TagStyle.Outline) })
      }
    }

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
