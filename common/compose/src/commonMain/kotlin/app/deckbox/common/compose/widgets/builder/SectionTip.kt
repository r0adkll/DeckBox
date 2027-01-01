package app.deckbox.common.compose.widgets.builder

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.deckbox.common.compose.icons.rounded.AddCard
import app.deckbox.common.compose.widgets.CardAspectRatio
import app.deckbox.common.compose.widgets.CardCornerRadius
import app.deckbox.common.compose.widgets.CardFace
import app.deckbox.core.cards.Card as GameCard
import app.deckbox.games.api.DeckTip

private val SuggestionShape = RoundedCornerShape(16.dp)

/**
 * The advice of an empty section. Design 0006, section 3 ("Tips").
 *
 * @param symbol token of the section's symbol, which is the tip's icon
 * @param position of the section on its board. It decides the colours, so that tips below each other differ
 * @param suggestedCard the card of the tip's suggestion, or null when it is not stored. The suggestion is then text
 * that cannot be tapped
 */
@Composable
internal fun SectionTip(
  tip: DeckTip,
  symbol: String?,
  position: Int,
  slots: BuilderSlots,
  suggestedCard: GameCard?,
  onClick: () -> Unit,
  onSuggestionClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val text = slots.tip(tip.label)
  val colors = tipColors(position)
  Card(
    modifier = modifier.padding(horizontal = 16.dp),
    colors = CardDefaults.cardColors(containerColor = colors.container),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(16.dp),
      modifier = Modifier
        .fillMaxWidth()
        .heightIn(min = 56.dp)
        .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
      Text(text.title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
      if (symbol != null) {
        // The title says it
        Box(Modifier.clearAndSetSemantics {}) { slots.symbol(symbol, Modifier) }
      }
    }
    Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp)) {
      text.lines.forEach { line ->
        Row(Modifier.padding(vertical = 2.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          Text("•", Modifier.clearAndSetSemantics {})
          Text(line)
        }
      }
    }
    tip.suggestion?.let { suggestion ->
      Suggestion(
        text = slots.label(suggestion.label),
        card = suggestedCard,
        accent = colors.accent,
        onClick = onSuggestionClick,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 16.dp),
      )
    }
    val action = text.action
    if (tip.pickerId != null && action != null) {
      OutlinedButton(
        onClick = onClick,
        colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.accent),
        border = BorderStroke(1.dp, colors.accent),
        modifier = Modifier
          .padding(start = 16.dp, end = 16.dp, bottom = 16.dp)
          .fillMaxWidth(),
      ) {
        Text(action, textAlign = TextAlign.Center)
      }
    }
  }
}

@Composable
private fun Suggestion(
  text: String,
  card: GameCard?,
  accent: Color,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier = modifier
      .fillMaxWidth()
      .border(1.dp, accent, SuggestionShape)
      .clip(SuggestionShape)
      .then(if (card != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
      .padding(16.dp),
  ) {
    if (card != null) {
      Box(
        Modifier
          .padding(end = 16.dp)
          .height(64.dp)
          .width(64.dp * CardAspectRatio)
          .clip(RoundedCornerShape(CardCornerRadius)),
      ) {
        CardFace(card.frontImage?.small)
      }
    }
    Text(text, style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
    if (card != null) {
      Icon(Icons.Rounded.AddCard, contentDescription = null, modifier = Modifier.padding(start = 8.dp))
    }
  }
}

private class TipColors(val container: Color, val accent: Color)

@Composable
private fun tipColors(position: Int): TipColors {
  val scheme = MaterialTheme.colorScheme
  return when (position % 3) {
    0 -> TipColors(scheme.primaryContainer, scheme.primary)
    1 -> TipColors(scheme.secondaryContainer, scheme.secondary)
    else -> TipColors(scheme.tertiaryContainer, scheme.tertiary)
  }
}
