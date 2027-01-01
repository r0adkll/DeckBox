package app.deckbox.ui.decks.builder

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.material.icons.Icons
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import app.deckbox.common.compose.icons.rounded.AddBoosterPack
import app.deckbox.common.compose.icons.rounded.AddCard
import app.deckbox.common.compose.overlays.showBottomSheetScreen
import app.deckbox.common.compose.widgets.builder.BuilderSlots
import app.deckbox.common.compose.widgets.builder.BuilderTipText
import app.deckbox.common.compose.widgets.builder.SectionBuilder
import app.deckbox.common.screens.BoosterPackPickerScreen
import app.deckbox.core.di.UiScope
import app.deckbox.core.games.Game
import app.deckbox.features.decks.api.screen.DeckBuilderScreen
import app.deckbox.games.api.Label
import app.deckbox.games.api.ui.GameScope
import app.deckbox.games.api.ui.LocalGameUis
import app.deckbox.games.api.ui.rememberBuilderSlots
import app.deckbox.ui.decks.builder.composables.DeckBuilderBottomSheet
import app.deckbox.ui.decks.builder.composables.DeckCheckSheet
import app.deckbox.ui.decks.builder.composables.DeckCheckSummary
import com.slack.circuit.codegen.annotations.CircuitInject
import com.slack.circuit.overlay.LocalOverlayHost
import deckbox.features.decks.ui.generated.resources.Res
import deckbox.features.decks.ui.generated.resources.deck_builder_add_booster_pack
import deckbox.features.decks.ui.generated.resources.deck_builder_add_cards
import deckbox.features.decks.ui.generated.resources.deck_error_message
import deckbox.features.decks.ui.generated.resources.deck_title_no_name
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

@CircuitInject(DeckBuilderScreen::class, UiScope::class)
@Composable
fun DeckBuilder(
  state: DeckBuilderUiState,
  modifier: Modifier = Modifier,
) {
  // The key has only the deck's id, so its game is known once it has loaded
  val game = state.session.deckOrNull()?.game
  if (game != null && game in LocalGameUis.current) {
    GameScope(game) { DeckBuilder(state, rememberBuilderSlots(), modifier) }
  } else {
    DeckBuilder(state, NoGameSlots, modifier)
  }
}

@Composable
private fun DeckBuilder(
  state: DeckBuilderUiState,
  slots: BuilderSlots,
  modifier: Modifier = Modifier,
) {
  val eventSink = state.eventSink
  val deck = state.session.deckOrNull()
  val check = state.check.dataOrNull
  var isCheckOpen by rememberSaveable { mutableStateOf(false) }
  var deckName by remember(deck != null) { mutableStateOf(TextFieldValue(deck?.name.orEmpty())) }
  SectionBuilder(
    sections = state.sections,
    counters = state.counters,
    slots = slots,
    title = if (deck != null && deckName.text.isBlank()) {
      AnnotatedString(
        stringResource(Res.string.deck_title_no_name),
        SpanStyle(
          fontStyle = FontStyle.Italic,
          color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
        ),
      )
    } else {
      AnnotatedString(deckName.text)
    },
    name = deckName,
    onNameChange = { value ->
      // Also called when only the cursor moves
      val isEdited = value.text != deckName.text
      deckName = value
      if (isEdited) eventSink(DeckBuilderUiEvent.EditName(value.text))
    },
    onNavClick = { eventSink(DeckBuilderUiEvent.NavigateBack) },
    onCardClick = { stack -> eventSink(DeckBuilderUiEvent.CardClick(stack.card)) },
    onAddCardClick = { stack -> eventSink(DeckBuilderUiEvent.IncrementCard(stack.card)) },
    onRemoveCardClick = { stack -> eventSink(DeckBuilderUiEvent.DecrementCard(stack.card.key)) },
    errorMessage = stringResource(Res.string.deck_error_message),
    onRetry = { eventSink(DeckBuilderUiEvent.RetryDeck) },
    floatingActionButton = { isScrolled ->
      if (deck != null) {
        ExtendedFloatingActionButton(
          expanded = !isScrolled,
          onClick = { eventSink(DeckBuilderUiEvent.AddCards()) },
          text = { Text(stringResource(Res.string.deck_builder_add_cards)) },
          // Always described: the button hides its text from screen readers
          icon = { Icon(Icons.Rounded.AddCard, stringResource(Res.string.deck_builder_add_cards)) },
        )
      }
    },
    modifier = modifier,
    onTipClick = { tip -> eventSink(DeckBuilderUiEvent.AddCards(pickerId = tip.pickerId)) },
    suggestedCards = state.suggestedCards,
    onSuggestionClick = { suggestion ->
      state.suggestedCards[suggestion.card]?.let { card ->
        eventSink(DeckBuilderUiEvent.IncrementCard(card, suggestion.count))
      }
    },
    uncheckedCards = check?.uncheckedCards ?: persistentSetOf(),
    mark = state.mark,
    format = state.formatTag?.let { Label(it.labelKey) },
    topBarActions = {
      if (deck != null) AddBoosterPackButton(deck.game, eventSink)
    },
    headerContent = {
      // Always an item, or the list would stay at the section below it when the check arrives
      item(key = "check", span = { GridItemSpan(maxLineSpan) }) {
        if (check != null) {
          DeckCheckSummary(check, onClick = { isCheckOpen = true }, modifier = Modifier.padding(top = 8.dp))
        }
      }
    },
    bottomSheetContent = { DeckBuilderBottomSheet(state) },
  )

  if (isCheckOpen && check != null) {
    DeckCheckSheet(
      check = check,
      onCardClick = { card ->
        isCheckOpen = false
        eventSink(DeckBuilderUiEvent.CardClick(card))
      },
      onDismiss = { isCheckOpen = false },
    )
  }
}

@Composable
private fun AddBoosterPackButton(game: Game, eventSink: (DeckBuilderUiEvent) -> Unit) {
  val coroutineScope = rememberCoroutineScope()
  val overlayHost = LocalOverlayHost.current
  IconButton(
    onClick = {
      coroutineScope.launch {
        when (val result = overlayHost.showBottomSheetScreen(BoosterPackPickerScreen(game))) {
          BoosterPackPickerScreen.Response.NewPack -> eventSink(DeckBuilderUiEvent.NewBoosterPack)
          is BoosterPackPickerScreen.Response.Pack -> eventSink(DeckBuilderUiEvent.AddBoosterPack(result.id))
          null -> Unit // Do nothing
        }
      }
    },
  ) {
    Icon(Icons.Rounded.AddBoosterPack, contentDescription = stringResource(Res.string.deck_builder_add_booster_pack))
  }
}

/** Until the deck has loaded, or for a game this build does not have. Nothing that needs a game is drawn then. */
private val NoGameSlots = BuilderSlots(
  symbol = { _, _ -> },
  label = { "" },
  tip = { BuilderTipText(title = "", lines = emptyList(), action = null) },
)
