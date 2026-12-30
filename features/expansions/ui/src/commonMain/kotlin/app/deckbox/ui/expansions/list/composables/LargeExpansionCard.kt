package app.deckbox.ui.expansions.list.composables

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.deckbox.common.compose.widgets.CardHeader
import app.deckbox.common.compose.widgets.CollectionBar
import app.deckbox.common.compose.widgets.ImageAvatar
import app.deckbox.core.extensions.readableFormat
import app.deckbox.core.model.Collected
import app.deckbox.core.model.Expansion
import app.deckbox.core.model.Legality
import coil3.compose.rememberAsyncImagePainter
import deckbox.features.expansions.ui.generated.resources.Res
import deckbox.features.expansions.ui.generated.resources.collection
import deckbox.features.expansions.ui.generated.resources.collection_count_of_total
import deckbox.features.expansions.ui.generated.resources.expanded_legality
import deckbox.features.expansions.ui.generated.resources.expansion_release_date
import deckbox.features.expansions.ui.generated.resources.standard_legality
import deckbox.features.expansions.ui.generated.resources.unlimited_legality
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun LargeExpansionCard(
  collectedExpansion: Collected<Expansion>,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val expansion = collectedExpansion.item
  Card(
    modifier = modifier.fillMaxWidth(),
    onClick = onClick,
  ) {
    CardHeader(
      leading = {
        ImageAvatar(
          url = expansion.images.symbol,
          modifier = Modifier
            .background(
              color = MaterialTheme.colorScheme.primaryContainer,
              shape = CircleShape,
            ),
        )
      },
      title = {
        Text(expansion.name)
      },
      subtitle = {
        Text(expansion.series)
      },
      trailing = {
        IconButton(onClick = { /*TODO*/ }) {
          Icon(Icons.Rounded.FileDownload, contentDescription = null)
        }
      },
    )
    Logo(
      url = expansion.images.logo,
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 24.dp),
    )

//    Tags(
//      tags = buildList {
//        if (expansion.legalities?.standard == Legality.LEGAL) {
//          add(stringResource(Res.string.standard_legality))
//        }
//        if (expansion.legalities?.expanded == Legality.LEGAL) {
//          add(stringResource(Res.string.expanded_legality))
//        }
//      },
//      modifier = Modifier
//        .padding(
//          horizontal = 16.dp,
//          vertical = 8.dp,
//        ),
//    )

    CollectionCounter(
      count = collectedExpansion.count,
      total = expansion.printedTotal,
    )

    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.padding(
        start = 16.dp,
      ),
    ) {
      if (expansion.legalities?.standard == Legality.LEGAL) {
        Text(
          text = stringResource(Res.string.standard_legality),
          style = MaterialTheme.typography.labelMedium,
        )
      } else if (expansion.legalities?.expanded == Legality.LEGAL) {
        Text(
          text = stringResource(Res.string.expanded_legality),
          style = MaterialTheme.typography.labelMedium,
        )
      } else if (expansion.legalities?.unlimited == Legality.LEGAL) {
        Text(
          text = stringResource(Res.string.unlimited_legality),
          style = MaterialTheme.typography.labelMedium,
        )
      }

      Text(
        text = stringResource(Res.string.expansion_release_date, expansion.releaseDate.readableFormat),
        textAlign = TextAlign.End,
        style = MaterialTheme.typography.labelSmall.copy(
          color = MaterialTheme.colorScheme.outline,
        ),
        modifier = Modifier
          .weight(1f)
          .padding(16.dp),
      )
    }
  }
}

@Composable
private fun Logo(
  url: String,
  modifier: Modifier = Modifier,
) {
  val logoPainter = key(url) { rememberAsyncImagePainter(url) }
  Image(
    painter = logoPainter,
    contentDescription = "Logo", // TODO Use a string resource
    contentScale = ContentScale.Fit,
    modifier = modifier.height(150.dp),
  )
}

@Composable
private fun CollectionCounter(
  count: Int,
  total: Int,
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
        text = stringResource(Res.string.collection_count_of_total, count, total),
        style = MaterialTheme.typography.labelMedium.copy(textAlign = TextAlign.End),

        modifier = Modifier.weight(1f),
      )
    }

    CollectionBar(
      modifier = Modifier.padding(top = 4.dp),
      count = count,
      total = total,
    )
  }
}
