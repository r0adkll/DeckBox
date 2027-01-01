package app.deckbox.ui.decks.builder.composables

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.unit.dp
import app.deckbox.common.compose.widgets.CardTile
import app.deckbox.core.cards.Card
import app.deckbox.games.api.UncheckedReason
import app.deckbox.games.api.ValidationIssue
import app.deckbox.games.api.ui.LocalGameUi
import app.deckbox.ui.decks.builder.DeckCheck
import app.deckbox.ui.decks.builder.UncheckedGroup
import deckbox.features.decks.ui.generated.resources.Res
import deckbox.features.decks.ui.generated.resources.deck_check_copies
import deckbox.features.decks.ui.generated.resources.deck_check_copies_languages
import deckbox.features.decks.ui.generated.resources.deck_check_copies_title
import deckbox.features.decks.ui.generated.resources.deck_check_header_problems
import deckbox.features.decks.ui.generated.resources.deck_check_header_unchecked
import deckbox.features.decks.ui.generated.resources.deck_check_incomplete
import deckbox.features.decks.ui.generated.resources.deck_check_incomplete_advice
import deckbox.features.decks.ui.generated.resources.deck_check_no_english_name
import deckbox.features.decks.ui.generated.resources.deck_check_no_english_name_advice
import deckbox.features.decks.ui.generated.resources.deck_check_no_problems
import deckbox.features.decks.ui.generated.resources.deck_check_note
import deckbox.features.decks.ui.generated.resources.deck_check_size_exactly
import deckbox.features.decks.ui.generated.resources.deck_check_size_max
import deckbox.features.decks.ui.generated.resources.deck_check_size_min
import deckbox.features.decks.ui.generated.resources.deck_check_title
import deckbox.features.decks.ui.generated.resources.deck_check_too_few
import deckbox.features.decks.ui.generated.resources.deck_check_too_many
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

private val SheetPadding = 24.dp

/** The details of a deck's check. Design 0006, section 2 ("Deck checks") and figure 09. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DeckCheckSheet(check: DeckCheck, onCardClick: (Card) -> Unit, onDismiss: () -> Unit) {
  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = rememberBottomSheetState(SheetValue.Hidden, setOf(SheetValue.Hidden, SheetValue.Expanded)),
  ) {
    DeckCheckDetails(check, onCardClick)
  }
}

@Composable
private fun DeckCheckDetails(check: DeckCheck, onCardClick: (Card) -> Unit) {
  Column(
    verticalArrangement = Arrangement.spacedBy(16.dp),
    modifier = Modifier
      .fillMaxWidth()
      .verticalScroll(rememberScrollState())
      .padding(start = SheetPadding, end = SheetPadding, bottom = SheetPadding),
  ) {
    Column {
      Text(
        text = stringResource(Res.string.deck_check_title),
        style = MaterialTheme.typography.titleLarge,
        modifier = Modifier.semantics { heading() },
      )
      if (check.isConstructionOnly) Detail(stringResource(Res.string.deck_check_note))
    }

    if (check.isValid) {
      HorizontalDivider()
      Text(stringResource(Res.string.deck_check_no_problems), style = MaterialTheme.typography.titleMedium)
    }

    if (check.problems.isNotEmpty()) {
      GroupHeader(stringResource(Res.string.deck_check_header_problems))
      check.problems.forEach { Problem(it) }
    }

    if (check.unchecked.isNotEmpty()) {
      GroupHeader(stringResource(Res.string.deck_check_header_unchecked))
      check.unchecked.forEach { Unchecked(it, onCardClick) }
    }
  }
}

@Composable
private fun GroupHeader(text: String) {
  HorizontalDivider()
  Text(
    text = text.uppercase(),
    style = MaterialTheme.typography.labelLarge,
    fontWeight = FontWeight.SemiBold,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
    modifier = Modifier.semantics { heading() },
  )
}

@Composable
private fun Problem(issue: ValidationIssue) {
  val (title, detail) = when (issue) {
    is ValidationIssue.DeckSize -> deckSizeText(issue)
    is ValidationIssue.CopyLimit -> copyLimitText(issue)
    is ValidationIssue.GameSpecific -> LocalGameUi.current.message(issue) to null
    is ValidationIssue.Unchecked -> return // Not a problem. See Unchecked below
  }
  Column {
    Text(title, style = MaterialTheme.typography.titleMedium)
    if (detail != null) Detail(detail)
  }
}

@Composable
private fun deckSizeText(issue: ValidationIssue.DeckSize): Pair<String, String> {
  val min = issue.min
  val max = issue.max
  val isTooSmall = min != null && issue.actual < min
  val limit = if (isTooSmall) min else max ?: issue.actual
  val title = if (isTooSmall) Res.string.deck_check_too_few else Res.string.deck_check_too_many
  val detail = when {
    min == max -> Res.plurals.deck_check_size_exactly
    isTooSmall -> Res.plurals.deck_check_size_min
    else -> Res.plurals.deck_check_size_max
  }
  return stringResource(title) to pluralStringResource(detail, issue.actual, issue.actual, limit)
}

@Composable
private fun copyLimitText(issue: ValidationIssue.CopyLimit): Pair<String, String> {
  val copies = pluralStringResource(Res.plurals.deck_check_copies, issue.actual, issue.actual, issue.limit)
  val isMixed = issue.cards.distinctBy { it.language }.size > 1
  return stringResource(Res.string.deck_check_copies_title, issue.name) to
    if (isMixed) "$copies ${stringResource(Res.string.deck_check_copies_languages)}" else copies
}

/** The cards, why they were not checked, and what to check by hand. */
@Composable
private fun Unchecked(group: UncheckedGroup, onCardClick: (Card) -> Unit) {
  val (reason, advice) = when (group.reason) {
    UncheckedReason.NoEnglishName ->
      Res.string.deck_check_no_english_name to Res.plurals.deck_check_no_english_name_advice
    UncheckedReason.Incomplete -> Res.string.deck_check_incomplete to Res.plurals.deck_check_incomplete_advice
  }
  group.cards.forEach { card ->
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
      CardTile(card, onClick = { onCardClick(card) }, modifier = Modifier.width(56.dp))
      Column(Modifier.weight(1f)) {
        // Tagged with its language, for screen readers and so that the right glyphs are chosen
        Text(
          text = AnnotatedString(card.name, SpanStyle(localeList = LocaleList(card.language))),
          style = MaterialTheme.typography.titleMedium,
        )
        Detail(stringResource(reason))
      }
    }
  }
  Detail(pluralStringResource(advice, group.keys.size))
}

@Composable
private fun Detail(text: String) {
  Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}
