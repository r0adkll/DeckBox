package app.deckbox.common.compose.widgets

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.deckbox.common.compose.imageloading.isLoading
import app.deckbox.core.cards.Card
import app.deckbox.features.settings.api.GameSettings.Companion.ENGLISH
import coil3.compose.AsyncImage
import coil3.compose.AsyncImagePainter
import deckbox.common.compose.generated.resources.Res
import deckbox.common.compose.generated.resources.card_loading_content_description
import deckbox.common.compose.generated.resources.pokemon_back_en
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

val CardCornerRadius = 8.dp

/** The width of a card divided by its height. */
const val CardAspectRatio = 0.7167969f

/**
 * A card of any game as its small front image, with its counts in the corner. Design 0006, section 3. It is as wide as
 * it is allowed to be, and its height follows.
 *
 * Until the image has loaded it shows a pulsing card back, and a still one if there is no image or it fails to load.
 *
 * @param card null while the card itself is loading. The tile then cannot be clicked
 * @param count the number of copies in what the list shows, such as a deck; null for no number
 * @param collected the number of copies in the collection; null for no number
 * @param showLanguage draws a [LanguageBadge] on a card that is not in English. Only for lists that can mix languages
 */
@Composable
fun CardTile(
  card: Card?,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  onLongClick: (() -> Unit)? = null,
  count: Int? = null,
  collected: Int? = null,
  showLanguage: Boolean = false,
) {
  CardTile(
    imageUrl = card?.frontImage?.small,
    name = card?.name,
    onClick = onClick,
    modifier = modifier,
    onLongClick = onLongClick,
    count = count,
    collected = collected,
    nameEn = card?.nameEn,
    language = card?.language ?: ENGLISH,
    showLanguage = showLanguage,
  )
}

/**
 * The same for a card of which only the image and the name are known, such as one from a screen key, or to show an
 * image of another size.
 *
 * @param imageUrl null if there is none
 * @param name as printed; null while the card is loading. The tile then cannot be clicked
 * @param nameEn the English name, if it is known
 * @param language the code of the language the card is printed in
 */
@Composable
fun CardTile(
  imageUrl: String?,
  name: String?,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  onLongClick: (() -> Unit)? = null,
  count: Int? = null,
  collected: Int? = null,
  nameEn: String? = null,
  language: String = ENGLISH,
  showLanguage: Boolean = false,
) {
  val badge = language.takeIf { showLanguage && name != null && it != ENGLISH }
  val description = when {
    name == null -> AnnotatedString(stringResource(Res.string.card_loading_content_description))
    // The badge is read out with the names, because a screen reader skips what is inside a tile that has a description
    badge != null -> spokenName(name, nameEn, language) + AnnotatedString(", ${languageName(badge)}")
    else -> spokenName(name, nameEn, language)
  }
  Box(
    modifier
      .aspectRatio(CardAspectRatio)
      .clip(RoundedCornerShape(CardCornerRadius))
      .combinedClickable(
        enabled = name != null,
        role = Role.Image,
        onClick = onClick,
        onLongClick = onLongClick,
      )
      .description(description),
  ) {
    CardFace(imageUrl, isCardLoading = name == null)
    if (badge != null) {
      LanguageBadge(badge, Modifier.align(Alignment.TopEnd).padding(6.dp).clearAndSetSemantics {})
    }
    Row(
      Modifier
        .align(Alignment.BottomStart)
        .clip(RoundedCornerShape(topEnd = CardCornerRadius)),
    ) {
      if (count != null) {
        Count(count, MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.onPrimary)
      }
      if (collected != null) {
        Count(collected, MaterialTheme.colorScheme.tertiary, MaterialTheme.colorScheme.onTertiary)
      }
    }
  }
}

/** The image of a card, or a card back in its place. It fills its parent and has no description. */
@Composable
internal fun CardFace(imageUrl: String?, isCardLoading: Boolean = false) {
  var imageState by remember(imageUrl) { mutableStateOf<AsyncImagePainter.State>(AsyncImagePainter.State.Empty) }
  if (imageUrl != null) {
    AsyncImage(
      model = imageUrl,
      contentDescription = null,
      onState = { imageState = it },
      modifier = Modifier.fillMaxSize(),
    )
  }
  if (isCardLoading || (imageUrl != null && imageState.isLoading)) {
    LoadingCardBack()
  } else if (imageUrl == null || imageState is AsyncImagePainter.State.Error) {
    CardBack()
  }
}

@Composable
private fun LoadingCardBack() {
  val alpha by rememberInfiniteTransition().animateFloat(
    initialValue = 0.5f,
    targetValue = 0.75f,
    animationSpec = infiniteRepeatable(tween(500), RepeatMode.Reverse),
  )
  CardBack(Modifier.graphicsLayer { this.alpha = alpha })
}

@Composable
private fun CardBack(modifier: Modifier = Modifier) {
  Image(
    painter = painterResource(Res.drawable.pokemon_back_en),
    contentDescription = null,
    modifier = modifier.fillMaxSize(),
  )
}

@Composable
private fun Count(count: Int, color: Color, contentColor: Color) {
  Text(
    text = count.toString(),
    style = MaterialTheme.typography.labelLarge,
    fontWeight = FontWeight.SemiBold,
    color = contentColor,
    modifier = Modifier
      .background(color)
      .padding(horizontal = 8.dp, vertical = 6.dp),
  )
}
