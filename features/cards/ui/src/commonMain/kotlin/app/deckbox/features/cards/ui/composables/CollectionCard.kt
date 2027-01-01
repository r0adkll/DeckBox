package app.deckbox.features.cards.ui.composables

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.UnfoldLess
import androidx.compose.material.icons.rounded.UnfoldMore
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.deckbox.common.compose.widgets.CollectionCounterListItem
import app.deckbox.features.cards.ui.VariantCount
import app.deckbox.ui.pricing.variantLabel
import deckbox.features.cards.ui.generated.resources.Res
import deckbox.features.cards.ui.generated.resources.in_collection
import org.jetbrains.compose.resources.stringResource

/** The variants of a card, and how many copies of each the user owns. Design 0004, section 5. */
@Composable
internal fun CollectionCard(
  variants: List<VariantCount>,
  onIncrementClick: (variant: String) -> Unit,
  onDecrementClick: (variant: String) -> Unit,
  modifier: Modifier = Modifier,
) {
  var isExpanded by remember { mutableStateOf(false) }

  OutlinedCard(
    modifier = modifier,
  ) {
    CollectionHeader(
      title = stringResource(Res.string.in_collection),
      totalCount = variants.sumOf { it.count },
      isExpanded = isExpanded,
      onToggleCollapseClick = { isExpanded = !isExpanded },
    )

    AnimatedVisibility(isExpanded) {
      Column {
        variants.forEach { variant ->
          CollectionCounterListItem(
            title = variantLabel(variant.name),
            count = variant.count,
            onIncrementClick = { onIncrementClick(variant.name) },
            onDecrementClick = { onDecrementClick(variant.name) },
            isIncrementEnabled = variant.isOffered,
            canDecrement = variant.plainCount > 0,
          )
        }
      }
    }
  }
}

@Composable
private fun CollectionHeader(
  title: String,
  totalCount: Int,
  isExpanded: Boolean,
  onToggleCollapseClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Row(
    modifier = modifier.clickable { onToggleCollapseClick() },
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Row(
      modifier = Modifier
        .weight(1f)
        .padding(16.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      val shape = RoundedCornerShape(50)
      Text(
        text = totalCount.toString(),
        style = MaterialTheme.typography.titleMedium,
        modifier = Modifier
          .background(
            color = MaterialTheme.colorScheme.secondaryContainer,
            shape = shape,
          )
          .border(
            width = 1.dp,
            color = MaterialTheme.colorScheme.secondary,
            shape = shape,
          )
          .padding(
            horizontal = 4.dp,
            vertical = 2.dp,
          ),
      )
      Spacer(Modifier.width(8.dp))
      Text(
        text = title,
        style = MaterialTheme.typography.titleMedium,
      )
    }

    IconButton(
      onClick = onToggleCollapseClick,
      modifier = Modifier.padding(end = 16.dp),
    ) {
      Icon(
        if (isExpanded) Icons.Rounded.UnfoldLess else Icons.Rounded.UnfoldMore,
        contentDescription = null,
      )
    }
  }
}
