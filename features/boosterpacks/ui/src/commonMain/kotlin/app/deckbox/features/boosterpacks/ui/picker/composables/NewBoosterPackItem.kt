package app.deckbox.features.boosterpacks.ui.picker.composables

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.deckbox.common.compose.icons.rounded.AddBoosterPack
import app.deckbox.common.compose.icons.rounded.NewBoosterPack
import deckbox.features.boosterpacks.ui.generated.resources.Res
import deckbox.features.boosterpacks.ui.generated.resources.fab_action_new_booster_pack
import org.jetbrains.compose.resources.stringResource

@Suppress("DEPRECATION") // ListItem: its replacement lays items out differently
@Composable
internal fun NewBoosterPackItem(
  modifier: Modifier = Modifier,
) {
  ListItem(
    headlineContent = {
      Text(
        text = stringResource(Res.string.fab_action_new_booster_pack),
        fontWeight = FontWeight.SemiBold,
      )
    },
    leadingContent = {
      Box(
        modifier = Modifier
          .size(56.dp)
          .clip(RoundedCornerShape(8.dp))
          .background(MaterialTheme.colorScheme.secondaryContainer),
        contentAlignment = Alignment.Center,
      ) {
        Icon(Icons.Rounded.NewBoosterPack, contentDescription = null)
      }
    },
    trailingContent = {
      Icon(Icons.Rounded.AddBoosterPack, contentDescription = null)
    },
    modifier = modifier,
  )
}
