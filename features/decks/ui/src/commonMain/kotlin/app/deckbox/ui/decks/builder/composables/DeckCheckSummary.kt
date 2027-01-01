package app.deckbox.ui.decks.builder.composables

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.deckbox.ui.decks.builder.DeckCheck
import deckbox.features.decks.ui.generated.resources.Res
import deckbox.features.decks.ui.generated.resources.deck_check_cards
import deckbox.features.decks.ui.generated.resources.deck_check_cards_of
import deckbox.features.decks.ui.generated.resources.deck_check_no_problems
import deckbox.features.decks.ui.generated.resources.deck_check_not_checked
import deckbox.features.decks.ui.generated.resources.deck_check_problems
import deckbox.features.decks.ui.generated.resources.deck_check_tap
import deckbox.features.decks.ui.generated.resources.deck_check_tap_construction
import deckbox.features.decks.ui.generated.resources.deck_check_unchecked_cards
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** One line on a deck's check, which opens the [DeckCheckSheet]. Design 0006, figure 09. */
@Composable
internal fun DeckCheckSummary(check: DeckCheck, onClick: () -> Unit, modifier: Modifier = Modifier) {
  OutlinedCard(
    onClick = onClick,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    modifier = modifier.fillMaxWidth(),
  ) {
    Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
      Text(check.summary(), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
      Text(
        text = stringResource(
          if (check.isConstructionOnly) Res.string.deck_check_tap_construction else Res.string.deck_check_tap,
        ),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

/** Says that there are no problems only if every card was checked. */
@Composable
private fun DeckCheck.summary(): String {
  val problemCount = problems.size
  val uncheckedCount = uncheckedCards.size
  val size = deckSize
  return buildList {
    if (problemCount > 0) add(pluralStringResource(Res.plurals.deck_check_problems, problemCount, problemCount))
    if (uncheckedCount > 0) {
      add(pluralStringResource(Res.plurals.deck_check_unchecked_cards, uncheckedCount, uncheckedCount))
    }
    if (isEmpty()) {
      add(stringResource(if (isValid) Res.string.deck_check_no_problems else Res.string.deck_check_not_checked))
    }
    add(
      if (size != null) {
        stringResource(Res.string.deck_check_cards_of, cardCount, size)
      } else {
        pluralStringResource(Res.plurals.deck_check_cards, cardCount, cardCount)
      },
    )
  }.joinToString(" · ")
}
