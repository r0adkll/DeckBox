package app.deckbox.common.compose.widgets

import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import deckbox.common.compose.generated.resources.Res
import deckbox.common.compose.generated.resources.card_placeholder_content_description
import deckbox.common.compose.generated.resources.pokemon_back_en
import deckbox.common.compose.generated.resources.pokemon_back_jap
import deckbox.common.compose.generated.resources.pokemon_back_legacy
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

enum class CardBackType(val resource: DrawableResource) {
  English(Res.drawable.pokemon_back_en),
  Japanese(Res.drawable.pokemon_back_jap),
  Legacy(Res.drawable.pokemon_back_legacy),
}

@Composable
fun PokemonCardBack(
  modifier: Modifier = Modifier,
  type: CardBackType = CardBackType.English,
) {
  Image(
    painter = painterResource(type.resource),
    contentDescription = stringResource(Res.string.card_placeholder_content_description),
    modifier = modifier,
  )
}
