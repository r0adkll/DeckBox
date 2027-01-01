package app.deckbox.features.cards.ui.composables

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.deckbox.core.cards.Card
import app.deckbox.core.cards.CardTextMode
import app.deckbox.games.api.ui.LocalGameUi
import deckbox.features.cards.ui.generated.resources.Res
import deckbox.features.cards.ui.generated.resources.info_artist
import deckbox.features.cards.ui.generated.resources.info_expansion
import deckbox.features.cards.ui.generated.resources.info_number
import deckbox.features.cards.ui.generated.resources.info_rarity
import org.jetbrains.compose.resources.stringResource

/** What every game's card has, then the attributes that only its own game has. Design 0006, section 3. */
@Composable
internal fun InfoCard(
  name: String,
  card: Card?,
  textMode: CardTextMode,
  modifier: Modifier = Modifier,
) {
  OutlinedCard(modifier) {
    Text(
      text = name,
      style = MaterialTheme.typography.headlineMedium,
      modifier = Modifier
        .fillMaxWidth()
        .padding(16.dp),
    )

    if (card != null) {
      InfoChipGroup(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 16.dp),
      ) {
        InfoChip(stringResource(Res.string.info_expansion)) {
          Text(card.expansion.name)
        }
        InfoChip(stringResource(Res.string.info_number)) {
          Text(card.printedNumber ?: card.number)
        }
        card.artist?.let { artist ->
          InfoChip(stringResource(Res.string.info_artist)) {
            Text(artist)
          }
        }
        card.rarity?.let { rarity ->
          InfoChip(stringResource(Res.string.info_rarity)) {
            Text(rarity)
          }
        }
      }

      LocalGameUi.current.Attributes(card, textMode, Modifier.padding(16.dp))
    }
  }
}
