package app.deckbox.ui.expansions.list.composables

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.deckbox.common.compose.widgets.CardHeader
import app.deckbox.common.compose.widgets.CollectionBar
import app.deckbox.core.cards.Expansion
import app.deckbox.core.extensions.readableFormat
import app.deckbox.ui.expansions.ExpansionName
import app.deckbox.ui.expansions.progressText
import app.deckbox.ui.expansions.progressTotal
import deckbox.features.expansions.ui.generated.resources.Res
import deckbox.features.expansions.ui.generated.resources.expansion_release_date
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun SmallExpansionCard(
  expansion: Expansion,
  collected: Int,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Card(
    modifier = modifier.fillMaxWidth(),
    onClick = onClick,
  ) {
    CardHeader(
      leading = {
        ExpansionLogo(expansion, Modifier.size(width = 100.dp, height = 48.dp))
      },
      title = {
        ExpansionName(expansion)
      },
      subtitle = {
        expansion.series?.let { Text(it) }
      },
      trailing = {
        IconButton(onClick = { /*TODO*/ }) {
          Icon(Icons.Rounded.FileDownload, contentDescription = null)
        }
      },
    )

    expansion.progressTotal?.let { total ->
      CollectionBar(
        modifier = Modifier.padding(horizontal = 16.dp),
        count = collected,
        total = total,
      )
    }

    Row(
      Modifier.padding(
        start = 16.dp,
        end = 16.dp,
        top = 8.dp,
        bottom = 16.dp,
      ),
    ) {
      Text(
        text = expansion.progressText(collected),
        style = MaterialTheme.typography.labelMedium.copy(
          textAlign = TextAlign.Start,
        ),
        modifier = Modifier.weight(1f),
      )
      expansion.releaseDate?.let { date ->
        Text(
          text = stringResource(Res.string.expansion_release_date, date.readableFormat),
          style = MaterialTheme.typography.labelMedium.copy(
            color = MaterialTheme.colorScheme.outline,
          ),
        )
      }
    }
  }
}
