package app.deckbox.common.compose.widgets

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp

/**
 * A disc with the start of [label], for a symbol that a game has no drawing for. Design 0006, sections 3 and 5.
 *
 * The text is sized to the disc and not to the user's font size, because it replaces a drawing.
 */
@Composable
fun GenericSymbol(label: String, modifier: Modifier = Modifier) {
  val textMeasurer = rememberTextMeasurer()
  val contentColor = MaterialTheme.colorScheme.onSecondaryContainer
  Spacer(
    modifier
      .size(24.dp)
      .semantics {
        role = Role.Image
        contentDescription = label
      }
      .background(MaterialTheme.colorScheme.secondaryContainer, CircleShape)
      .drawWithCache {
        val shortLabel = shortLabel(label)
        val scale = if (shortLabel.length == 1) SINGLE_TEXT_SCALE else TEXT_SCALE
        val style = TextStyle(
          color = contentColor,
          fontSize = (size.minDimension * scale).toSp(),
          fontWeight = FontWeight.SemiBold,
        )
        val text = textMeasurer.measure(shortLabel, style, softWrap = false, maxLines = 1)
        onDrawBehind {
          drawText(
            textLayoutResult = text,
            topLeft = Offset((size.width - text.size.width) / 2, (size.height - text.size.height) / 2),
          )
        }
      },
  )
}

private const val SINGLE_TEXT_SCALE = 0.6f
private const val TEXT_SCALE = 0.4f
private const val SHORT_LABEL_LENGTH = 2

private fun shortLabel(label: String): String =
  label.trim().take(SHORT_LABEL_LENGTH).dropLastWhile { it.isHighSurrogate() }
