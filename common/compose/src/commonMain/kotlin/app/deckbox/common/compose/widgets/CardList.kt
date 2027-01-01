package app.deckbox.common.compose.widgets

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.unit.dp
import app.deckbox.core.cards.Card

/**
 * A list of cards with a row for each: a small image, the printed name, and under it the English name of a card that is
 * not in English, the expansion and the number.
 *
 * @param cards without duplicates
 * @param trailingContent the end of a row, such as a count or a button
 */
@Composable
fun CardList(
  cards: List<Card>,
  onClick: (Card) -> Unit,
  modifier: Modifier = Modifier,
  state: LazyListState = rememberLazyListState(),
  contentPadding: PaddingValues = PaddingValues(),
  trailingContent: (@Composable (Card) -> Unit)? = null,
) {
  LazyColumn(modifier.fillMaxSize(), state, contentPadding) {
    // A string, because Android saves the keys in a `Bundle`, which cannot hold a CardKey
    items(cards, key = { it.key.value }) { card ->
      CardListItem(card, Modifier.clickable { onClick(card) }, trailingContent?.let { { it(card) } })
    }
  }
}

@Suppress("DEPRECATION") // ListItem: its replacement lays items out differently
@Composable
private fun CardListItem(card: Card, modifier: Modifier, trailingContent: (@Composable () -> Unit)?) {
  ListItem(
    // Tagged with its language, for screen readers and so that the right glyphs are chosen. Design 0006, section 8
    headlineContent = { Text(AnnotatedString(card.name, SpanStyle(localeList = LocaleList(card.language)))) },
    supportingContent = {
      val englishName = card.nameEn?.takeIf { it != card.name }
      Text(listOfNotNull(englishName, card.expansion.name, card.printedNumber ?: card.number).joinToString(" · "))
    },
    leadingContent = {
      Box(Modifier.width(40.dp).aspectRatio(CardAspectRatio).clip(RoundedCornerShape(4.dp))) {
        CardFace(card.frontImage?.small)
      }
    },
    trailingContent = trailingContent,
    modifier = modifier,
  )
}
