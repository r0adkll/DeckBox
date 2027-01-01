package app.deckbox.common.compose.widgets.builder

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.unit.dp
import app.deckbox.common.compose.icons.EvolutionLink
import app.deckbox.core.cards.Card
import app.deckbox.core.cards.Stacked
import app.deckbox.games.api.DeckItem

private val LinkWidth = 16.dp
private val PrintSpacing = 1.dp
private val LinkPaddingVertical = 6.dp
private const val LINK_MILLIS = 5000

/** The stages of [group] in one row that scrolls sideways, with a moving link between each and the next. */
@Composable
internal fun CardGroup(
  group: DeckItem.Group,
  modifier: Modifier = Modifier,
  contentPadding: PaddingValues = PaddingValues(),
  cardContent: @Composable (Stacked<Card>) -> Unit,
) {
  val progress = rememberInfiniteTransition().animateFloat(
    initialValue = 0f,
    targetValue = 1f,
    animationSpec = infiniteRepeatable(tween(LINK_MILLIS, easing = LinearEasing)),
  )
  Row(
    modifier
      .horizontalScroll(rememberScrollState())
      .padding(contentPadding)
      .height(IntrinsicSize.Min),
  ) {
    group.stages.forEachIndexed { index, prints ->
      if (index > 0) StageLink(progress)
      Row(horizontalArrangement = Arrangement.spacedBy(PrintSpacing)) {
        prints.forEach { stack ->
          key(stack.card.key.value) { cardContent(stack) }
        }
      }
    }
  }
}

@Composable
private fun StageLink(progress: State<Float>) {
  val painter = rememberVectorPainter(EvolutionLink)
  Spacer(
    Modifier
      .padding(vertical = LinkPaddingVertical)
      .width(LinkWidth)
      .fillMaxHeight()
      .clipToBounds()
      .drawBehind {
        // The pattern repeats, so a second copy follows the first
        val pattern = Size(size.height * painter.intrinsicSize.width / painter.intrinsicSize.height, size.height)
        val offset = progress.value * pattern.width
        listOf(offset - pattern.width, offset).forEach { left ->
          translate(left = left) { with(painter) { draw(pattern) } }
        }
      },
  )
}
