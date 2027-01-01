package app.deckbox.ui.expansions

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.style.TextOverflow
import app.deckbox.common.compose.widgets.englishNameBeside
import app.deckbox.common.compose.widgets.printedText
import app.deckbox.core.cards.Expansion

/** The printed name, and the English one under it where the catalog has it. To be used in a column. Design 0006. */
@Composable
internal fun ExpansionName(expansion: Expansion, englishMaxLines: Int = Int.MAX_VALUE) {
  Text(printedText(expansion.name, expansion.language))
  expansion.englishNameBeside?.let { name ->
    Text(
      text = name,
      style = MaterialTheme.typography.bodyMedium,
      maxLines = englishMaxLines,
      overflow = TextOverflow.Ellipsis,
    )
  }
}
