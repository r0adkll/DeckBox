package app.deckbox.features.cards.ui.composables

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import app.deckbox.common.compose.widgets.ChoiceSwitch
import app.deckbox.common.compose.widgets.description
import app.deckbox.common.compose.widgets.englishNameBeside
import app.deckbox.common.compose.widgets.printedText
import app.deckbox.common.compose.widgets.stringResourceOfName
import app.deckbox.core.cards.Card
import app.deckbox.core.cards.CardTextMode
import app.deckbox.games.api.ui.LocalGameUi
import deckbox.features.cards.ui.generated.resources.Res
import deckbox.features.cards.ui.generated.resources.card_text_english
import deckbox.features.cards.ui.generated.resources.card_text_no_translation
import deckbox.features.cards.ui.generated.resources.card_text_printed
import deckbox.features.cards.ui.generated.resources.card_text_switch
import deckbox.features.cards.ui.generated.resources.info_artist
import deckbox.features.cards.ui.generated.resources.info_expansion
import deckbox.features.cards.ui.generated.resources.info_number
import deckbox.features.cards.ui.generated.resources.info_open_expansion
import deckbox.features.cards.ui.generated.resources.info_rarity
import kotlinx.collections.immutable.persistentListOf
import org.jetbrains.compose.resources.stringResource

/** What every game's card has, then the attributes that only its own game has. Design 0006, section 3. */
@Composable
internal fun InfoCard(
  name: AnnotatedString,
  card: Card?,
  textMode: CardTextMode,
  canSwitchText: Boolean,
  isUntranslated: Boolean,
  onTextModeChange: (CardTextMode) -> Unit,
  onOpenExpansion: () -> Unit,
  modifier: Modifier = Modifier,
) {
  OutlinedCard(modifier) {
    Column(
      Modifier
        .fillMaxWidth()
        .padding(16.dp),
    ) {
      Text(name, style = MaterialTheme.typography.headlineMedium)
      card?.englishNameBeside?.let { englishName ->
        Text(
          text = englishName,
          style = MaterialTheme.typography.titleMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }

    if (card != null) {
      InfoChipGroup(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 16.dp),
      ) {
        InfoChip(stringResource(Res.string.info_expansion)) {
          ExpansionLink(printedText(card.expansion.name, card.language), onOpenExpansion)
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

      val belowInfo = Modifier.padding(start = 16.dp, top = 16.dp, end = 16.dp)
      if (canSwitchText) {
        CardTextSwitch(textMode, onTextModeChange, belowInfo)
      } else if (isUntranslated) {
        Text(
          text = stringResource(Res.string.card_text_no_translation),
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = belowInfo,
        )
      }

      LocalGameUi.current.Attributes(card, textMode, Modifier.padding(16.dp))
    }
  }
}

/** The expansion's name, which opens the expansion. */
@Composable
private fun ExpansionLink(name: AnnotatedString, onClick: () -> Unit, modifier: Modifier = Modifier) {
  val description = stringResourceOfName(Res.string.info_open_expansion, name)
  Box(
    modifier
      .clickable(role = Role.Button, onClick = onClick)
      // As text where the name has a language, which a content description cannot have
      .description(description),
  ) {
    Text(
      text = name,
      color = MaterialTheme.colorScheme.primary,
      textDecoration = TextDecoration.Underline,
      // Or it would be read twice
      modifier = Modifier.clearAndSetSemantics {},
    )
  }
}

/** Chooses which text every card that is not in English shows. Design 0006, section 2 ("Card text"). */
@Composable
private fun CardTextSwitch(mode: CardTextMode, onModeChange: (CardTextMode) -> Unit, modifier: Modifier = Modifier) {
  ChoiceSwitch(
    name = stringResource(Res.string.card_text_switch),
    options = TextModes,
    selected = mode,
    onSelect = onModeChange,
    label = {
      AnnotatedString(
        stringResource(
          when (it) {
            CardTextMode.Printed -> Res.string.card_text_printed
            CardTextMode.English -> Res.string.card_text_english
          },
        ),
      )
    },
    modifier = modifier,
  )
}

private val TextModes = persistentListOf(CardTextMode.Printed, CardTextMode.English)
