package app.deckbox.features.settings.ui.composables

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/** Something worth knowing about the settings around it. */
@Composable
internal fun InfoNotice(
  text: String,
  modifier: Modifier = Modifier,
  title: String? = null,
  action: (@Composable () -> Unit)? = null,
) {
  Surface(
    color = MaterialTheme.colorScheme.surfaceVariant,
    shape = MaterialTheme.shapes.medium,
    modifier = modifier.padding(16.dp),
  ) {
    Column(
      verticalArrangement = Arrangement.spacedBy(4.dp),
      modifier = Modifier.padding(16.dp),
    ) {
      if (title != null) {
        Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
      }
      Text(text, style = MaterialTheme.typography.bodyMedium)
      action?.invoke()
    }
  }
}
