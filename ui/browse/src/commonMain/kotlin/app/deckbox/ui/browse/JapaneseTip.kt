package app.deckbox.ui.browse

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import deckbox.ui.browse.generated.resources.Res
import deckbox.ui.browse.generated.resources.browse_japanese_tip_dismiss
import deckbox.ui.browse.generated.resources.browse_japanese_tip_open_settings
import deckbox.ui.browse.generated.resources.browse_japanese_tip_text
import deckbox.ui.browse.generated.resources.browse_japanese_tip_title
import org.jetbrains.compose.resources.stringResource

/** Says that Japanese cards can be switched on. Design 0006, section 2 ("The tip"); wording in 0005, Appendix E. */
@Composable
internal fun JapaneseTip(onOpenSettings: () -> Unit, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
  Card(
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
    modifier = modifier.fillMaxWidth(),
  ) {
    Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp)) {
      Text(stringResource(Res.string.browse_japanese_tip_title), style = MaterialTheme.typography.titleMedium)
      Text(
        text = stringResource(Res.string.browse_japanese_tip_text),
        style = MaterialTheme.typography.bodyMedium,
        modifier = Modifier.padding(top = 4.dp),
      )
    }
    FlowRow(
      horizontalArrangement = Arrangement.End,
      modifier = Modifier
        .align(Alignment.End)
        .padding(horizontal = 8.dp, vertical = 4.dp),
    ) {
      TextButton(onClick = onDismiss) { Text(stringResource(Res.string.browse_japanese_tip_dismiss)) }
      TextButton(onClick = onOpenSettings) { Text(stringResource(Res.string.browse_japanese_tip_open_settings)) }
    }
  }
}
