package app.deckbox.features.boosterpacks.ui.picker.composables

import androidx.compose.foundation.Image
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
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import app.deckbox.common.compose.extensions.timeAgo
import app.deckbox.common.compose.icons.outline.BoosterPack
import app.deckbox.common.compose.icons.rounded.AddBoosterPack
import app.deckbox.features.boosterpacks.api.user.BoosterPackSummary
import coil3.compose.rememberAsyncImagePainter
import deckbox.features.boosterpacks.ui.generated.resources.Res
import deckbox.features.boosterpacks.ui.generated.resources.booster_pack_no_name
import deckbox.features.boosterpacks.ui.generated.resources.deck_last_updated
import org.jetbrains.compose.resources.stringResource

@Suppress("DEPRECATION") // ListItem: its replacement lays items out differently
@Composable
internal fun BoosterPackPickerItem(
  pack: BoosterPackSummary,
  modifier: Modifier = Modifier,
) {
  ListItem(
    headlineContent = { Text(boosterPackTitle(pack)) },
    supportingContent = { Text(stringResource(Res.string.deck_last_updated, pack.boosterPack.updatedAt.timeAgo)) },
    leadingContent = {
      Thumbnail(pack)
    },
    trailingContent = {
      Icon(Icons.Rounded.AddBoosterPack, contentDescription = null)
    },
    modifier = modifier,
  )
}

@Composable
private fun boosterPackTitle(pack: BoosterPackSummary): AnnotatedString {
  val name = pack.boosterPack.name
  return if (name.isNullOrBlank()) {
    AnnotatedString(
      text = stringResource(Res.string.booster_pack_no_name),
      spanStyle = SpanStyle(
        fontStyle = FontStyle.Italic,
        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f), // This is the ListItem disabled headline color
      ),
    )
  } else {
    AnnotatedString(name)
  }
}

@Composable
private fun Thumbnail(
  pack: BoosterPackSummary,
  modifier: Modifier = Modifier,
) {
  val packImage = pack.images.firstOrNull()

  val shape = RoundedCornerShape(8.dp)
  if (packImage != null) {
    val painter = key(packImage) { rememberAsyncImagePainter(packImage) }
    Image(
      painter = painter,
      contentDescription = null,
      contentScale = ContentScale.Crop,
      modifier = modifier
        .size(56.dp)
        .clip(shape)
        .background(MaterialTheme.colorScheme.secondaryContainer),
    )
  } else {
    Box(
      modifier = modifier
        .size(56.dp)
        .clip(shape)
        .background(MaterialTheme.colorScheme.secondaryContainer),
      contentAlignment = Alignment.Center,
    ) {
      Icon(
        Icons.Outlined.BoosterPack,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onSecondaryContainer,
      )
    }
  }
}
