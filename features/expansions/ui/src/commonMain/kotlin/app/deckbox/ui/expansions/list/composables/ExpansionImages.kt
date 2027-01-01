package app.deckbox.ui.expansions.list.composables

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import app.deckbox.common.compose.widgets.Avatar
import app.deckbox.common.compose.widgets.ImageAvatar
import app.deckbox.common.compose.widgets.describe
import app.deckbox.common.compose.widgets.printedText
import app.deckbox.common.compose.widgets.stringResourceOfName
import app.deckbox.core.cards.Expansion
import coil3.compose.AsyncImage
import deckbox.features.expansions.ui.generated.resources.Res
import deckbox.features.expansions.ui.generated.resources.expansion_logo

/** The logo, or the code of an expansion that has none. Design 0006, Appendix D. */
@Composable
internal fun ExpansionLogo(expansion: Expansion, modifier: Modifier = Modifier) {
  val logo = expansion.logo
  if (logo != null) {
    val name = printedText(expansion.name, expansion.language)
    val description = stringResourceOfName(Res.string.expansion_logo, name)
    AsyncImage(
      model = logo,
      contentDescription = null,
      contentScale = ContentScale.Fit,
      modifier = modifier.semantics {
        role = Role.Image
        describe(description)
      },
    )
  } else {
    Box(modifier, contentAlignment = Alignment.Center) {
      expansion.code?.let { Text(it, style = MaterialTheme.typography.titleLarge, maxLines = 1) }
    }
  }
}

/** The symbol on a disc, or the code of an expansion that has none. */
@Composable
internal fun ExpansionSymbol(expansion: Expansion, modifier: Modifier = Modifier) {
  val disc = modifier.background(MaterialTheme.colorScheme.primaryContainer, CircleShape)
  val symbol = expansion.symbol
  if (symbol != null) {
    key(symbol) { ImageAvatar(symbol, disc) }
  } else {
    Avatar(disc) {
      expansion.code?.let { code ->
        Text(
          text = code,
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onPrimaryContainer,
          maxLines = 1,
          modifier = Modifier.align(Alignment.Center),
        )
      }
    }
  }
}
