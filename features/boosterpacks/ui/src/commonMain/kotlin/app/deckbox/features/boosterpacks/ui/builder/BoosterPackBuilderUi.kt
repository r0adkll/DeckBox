package app.deckbox.features.boosterpacks.ui.builder

import androidx.compose.foundation.layout.padding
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import app.deckbox.common.compose.icons.rounded.AddCard
import app.deckbox.common.compose.icons.rounded.AddDeck
import app.deckbox.common.compose.overlays.showBottomSheetScreen
import app.deckbox.common.compose.widgets.CatalogNotice
import app.deckbox.common.compose.widgets.CatalogNoticeSubject
import app.deckbox.common.compose.widgets.builder.BuilderSlots
import app.deckbox.common.compose.widgets.builder.BuilderTipText
import app.deckbox.common.compose.widgets.builder.SectionBuilder
import app.deckbox.common.screens.BoosterPackBuilderScreen
import app.deckbox.core.coroutines.map
import app.deckbox.core.di.UiScope
import app.deckbox.features.boosterpacks.ui.builder.BoosterPackBuilderUiEvent.AddCards
import app.deckbox.features.boosterpacks.ui.builder.BoosterPackBuilderUiEvent.AddToDeck
import app.deckbox.features.boosterpacks.ui.builder.BoosterPackBuilderUiEvent.CardClick
import app.deckbox.features.boosterpacks.ui.builder.BoosterPackBuilderUiEvent.DecrementCard
import app.deckbox.features.boosterpacks.ui.builder.BoosterPackBuilderUiEvent.EditName
import app.deckbox.features.boosterpacks.ui.builder.BoosterPackBuilderUiEvent.IncrementCard
import app.deckbox.features.boosterpacks.ui.builder.BoosterPackBuilderUiEvent.NavigateBack
import app.deckbox.features.boosterpacks.ui.builder.BoosterPackBuilderUiEvent.NewDeck
import app.deckbox.features.boosterpacks.ui.builder.BoosterPackBuilderUiEvent.OpenDirectModeSettings
import app.deckbox.features.boosterpacks.ui.builder.BoosterPackBuilderUiEvent.RefreshValue
import app.deckbox.features.boosterpacks.ui.builder.BoosterPackBuilderUiEvent.RetryPack
import app.deckbox.features.boosterpacks.ui.builder.BoosterPackBuilderUiEvent.RetryValue
import app.deckbox.features.decks.api.screen.DeckPickerScreen
import app.deckbox.games.api.ui.GameScope
import app.deckbox.games.api.ui.rememberBuilderSlots
import app.deckbox.ui.pricing.ValueSummary
import com.slack.circuit.codegen.annotations.CircuitInject
import com.slack.circuit.overlay.LocalOverlayHost
import deckbox.features.boosterpacks.ui.generated.resources.Res
import deckbox.features.boosterpacks.ui.generated.resources.booster_pack_add_cards
import deckbox.features.boosterpacks.ui.generated.resources.booster_pack_error_message
import deckbox.features.boosterpacks.ui.generated.resources.booster_pack_title_no_name
import deckbox.features.boosterpacks.ui.generated.resources.booster_pack_value
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

/** For a pack that has not loaded, whose game is not known. It has nothing to word or draw. */
private val NoSlots = BuilderSlots(
  symbol = { _, _ -> },
  label = { "" },
  tip = { BuilderTipText(title = "", lines = emptyList(), action = null) },
)

@CircuitInject(BoosterPackBuilderScreen::class, UiScope::class)
@Composable
fun BoosterPackBuilder(
  state: BoosterPackBuilderUiState,
  modifier: Modifier = Modifier,
) {
  val game = state.pack.dataOrNull?.boosterPack?.game
  if (game == null) {
    BoosterPackBuilder(state, NoSlots, modifier)
  } else {
    GameScope(game) { BoosterPackBuilder(state, rememberBuilderSlots(), modifier) }
  }
}

@Composable
private fun BoosterPackBuilder(
  state: BoosterPackBuilderUiState,
  slots: BuilderSlots,
  modifier: Modifier = Modifier,
) {
  val coroutineScope = rememberCoroutineScope()
  val overlayHost = LocalOverlayHost.current
  val eventSink = state.eventSink
  val pack = state.pack.dataOrNull

  // What is typed shows at once, and is stored after it
  var name by remember { mutableStateOf(TextFieldValue(pack?.boosterPack?.name.orEmpty())) }

  SectionBuilder(
    sections = state.pack.map { it.sections },
    counters = pack?.counters ?: persistentListOf(),
    slots = slots,
    name = name,
    onNameChange = { value ->
      // Also called when only the cursor moves
      if (value.text != name.text) eventSink(EditName(value.text))
      name = value
    },
    title = when {
      pack == null -> AnnotatedString("")
      name.text.isBlank() -> AnnotatedString(
        stringResource(Res.string.booster_pack_title_no_name),
        SpanStyle(
          fontStyle = FontStyle.Italic,
          color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
        ),
      )
      else -> AnnotatedString(name.text)
    },
    errorMessage = stringResource(Res.string.booster_pack_error_message),
    onRetry = { eventSink(RetryPack) },
    floatingActionButton = { isScrolled ->
      if (pack != null) {
        ExtendedFloatingActionButton(
          expanded = !isScrolled,
          onClick = { eventSink(AddCards) },
          text = { Text(stringResource(Res.string.booster_pack_add_cards)) },
          // Always described: the button hides its text from screen readers
          icon = { Icon(Icons.Rounded.AddCard, stringResource(Res.string.booster_pack_add_cards)) },
          containerColor = MaterialTheme.colorScheme.secondaryContainer,
        )
      }
    },
    topBarActions = {
      if (pack != null) {
        IconButton(
          onClick = {
            coroutineScope.launch {
              when (val result = overlayHost.showBottomSheetScreen(DeckPickerScreen(pack.boosterPack.game))) {
                DeckPickerScreen.Response.NewDeck -> eventSink(NewDeck)
                is DeckPickerScreen.Response.Deck -> eventSink(AddToDeck(result))
                null -> Unit // Do Nothing
              }
            }
          },
        ) {
          Icon(
            Icons.Rounded.AddDeck,
            contentDescription = null,
          )
        }
      }
    },
    onNavClick = { eventSink(NavigateBack) },
    onCardClick = { stack -> eventSink(CardClick(stack.card)) },
    onAddCardClick = { stack -> eventSink(IncrementCard(stack.card)) },
    onRemoveCardClick = { stack -> eventSink(DecrementCard(stack.card.key)) },
    columns = 4,
    cardSpacing = 8.dp,
    modifier = modifier,
    bottomSheetContent = {
      if (pack != null) {
        val onOpenSettings = { eventSink(OpenDirectModeSettings) }.takeIf { state.catalog.canOpenSettings }
        ValueSummary(
          title = stringResource(Res.string.booster_pack_value),
          state = state.value,
          onRetry = { eventSink(RetryValue) },
          onRefresh = { eventSink(RefreshValue) },
          onOpenSettings = onOpenSettings,
          connectScrydex = {
            state.catalog.blocked?.let {
              CatalogNotice(it, onOpenSettings, onRefresh = {}, subject = CatalogNoticeSubject.Prices)
            }
          },
          modifier = Modifier.padding(horizontal = 16.dp),
        )
      }
    },
  )
}
