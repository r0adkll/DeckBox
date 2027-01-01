package app.deckbox.ui.browse

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.deckbox.games.api.Label
import app.deckbox.games.api.ui.LocalGameUi
import app.deckbox.ui.filter.sheet.FixedFilterChip

/** The part of the search that the card picker fixes. Design 0006, section 3. */
@Composable
internal fun PickerChip(label: Label, modifier: Modifier = Modifier) {
  FixedFilterChip(LocalGameUi.current.label(label), modifier)
}
