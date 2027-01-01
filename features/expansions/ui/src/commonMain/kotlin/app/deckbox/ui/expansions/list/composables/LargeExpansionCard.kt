package app.deckbox.ui.expansions.list.composables

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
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
import deckbox.features.expansions.ui.generated.resources.collection
import deckbox.features.expansions.ui.generated.resources.expansion_release_date
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun LargeExpansionCard(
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
        ExpansionSymbol(expansion)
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
    ExpansionLogo(
      expansion = expansion,
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 24.dp)
        .height(150.dp),
    )

    CollectionCounter(expansion, collected)

    expansion.releaseDate?.let { date ->
      Text(
        text = stringResource(Res.string.expansion_release_date, date.readableFormat),
        style = MaterialTheme.typography.labelSmall.copy(
          color = MaterialTheme.colorScheme.outline,
        ),
        modifier = Modifier
          .align(Alignment.End)
          .padding(16.dp),
      )
    }
  }
}

@Composable
private fun CollectionCounter(
  expansion: Expansion,
  collected: Int,
  modifier: Modifier = Modifier,
) {
  Column(
    modifier
      .padding(top = 8.dp)
      .padding(horizontal = 16.dp),
  ) {
    Row {
      Text(
        text = stringResource(Res.string.collection),
        style = MaterialTheme.typography.labelMedium,
      )
      Text(
        text = expansion.progressText(collected),
        style = MaterialTheme.typography.labelMedium.copy(textAlign = TextAlign.End),

        modifier = Modifier.weight(1f),
      )
    }

    expansion.progressTotal?.let { total ->
      CollectionBar(
        modifier = Modifier.padding(top = 4.dp),
        count = collected,
        total = total,
      )
    }
  }
}
