package app.deckbox.ui.filter.sheet

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import deckbox.ui.filter.generated.resources.Res
import deckbox.ui.filter.generated.resources.sheet_fixed_filter
import org.jetbrains.compose.resources.stringResource

/** A filter that the screen sets and the user cannot change. It cannot be clicked or removed. See [FilterSheet]. */
@Composable
fun FixedFilterChip(text: String, modifier: Modifier = Modifier) {
  val description = stringResource(Res.string.sheet_fixed_filter, text)
  Surface(
    shape = MaterialTheme.shapes.small,
    color = MaterialTheme.colorScheme.secondaryContainer,
    modifier = modifier.clearAndSetSemantics { contentDescription = description },
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      modifier = Modifier.padding(start = 8.dp, end = 16.dp, top = 6.dp, bottom = 6.dp),
    ) {
      Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
      Text(text, style = MaterialTheme.typography.labelLarge)
    }
  }
}
