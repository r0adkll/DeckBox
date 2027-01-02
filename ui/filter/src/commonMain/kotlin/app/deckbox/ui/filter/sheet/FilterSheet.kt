package app.deckbox.ui.filter.sheet

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.deckbox.games.api.Label
import app.deckbox.games.api.ui.LocalGameUi
import deckbox.ui.filter.generated.resources.Res
import deckbox.ui.filter.generated.resources.sheet_clear_all
import deckbox.ui.filter.generated.resources.sheet_expansion_cleared
import deckbox.ui.filter.generated.resources.sheet_group_more
import deckbox.ui.filter.generated.resources.sheet_show_results
import deckbox.ui.filter.generated.resources.sheet_title
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

/**
 * The filter sheet of any game, over the screen that has it. Design 0006, section 4 and Appendix F.
 *
 * Call it at all times inside a [GameScope][app.deckbox.games.api.ui.GameScope], also while it is closed: it is then
 * that a change of language clears the expansion filter, which it says in a snackbar. It also offers to undo *Clear all*
 * in [AppliedFilters].
 *
 * @param snackbarHostState the one of the screen
 * @param fixedFilter says what else the screen filters by, above the user's own selections. Clearing them leaves it
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FilterSheet(
  state: FilterUiState,
  snackbarHostState: SnackbarHostState,
  modifier: Modifier = Modifier,
  fixedFilter: (@Composable () -> Unit)? = null,
) {
  val eventSink by rememberUpdatedState(state.eventSink)

  if (state.expansionCleared) {
    val message = stringResource(Res.string.sheet_expansion_cleared)
    // Resources can take a frame to load, when the text is still blank
    LaunchedEffect(message, snackbarHostState) {
      if (message.isEmpty()) return@LaunchedEffect
      val _ = snackbarHostState.showSnackbar(message)
      eventSink(FilterUiEvent.ExpansionNoticeShown)
    }
  }

  if (state.canUndoClear) UndoClearSnackbar(snackbarHostState, state.eventSink)

  if (state.isOpen) {
    val sheetState = rememberBottomSheetState(SheetValue.Hidden, setOf(SheetValue.Hidden, SheetValue.Expanded))
    val coroutineScope = rememberCoroutineScope()
    val close: () -> Unit = {
      coroutineScope
        .launch { sheetState.hide() }
        .invokeOnCompletion { eventSink(FilterUiEvent.Close) }
    }
    ModalBottomSheet(
      onDismissRequest = { eventSink(FilterUiEvent.Close) },
      sheetState = sheetState,
      modifier = modifier.onKeyEvent { event ->
        val isEscape = event.key == Key.Escape && event.type == KeyEventType.KeyDown
        if (isEscape) close()
        isEscape
      },
    ) {
      FilterSheetContent(
        state = state,
        onShowResults = close,
        modifier = Modifier.imePadding(),
        fixedFilter = fixedFilter,
      )
    }
  }
}

/** The fields, or the list of the field that was opened from its row. */
@Composable
internal fun FilterSheetContent(
  state: FilterUiState,
  onShowResults: () -> Unit,
  modifier: Modifier = Modifier,
  fixedFilter: (@Composable () -> Unit)? = null,
) {
  var openField by rememberSaveable { mutableStateOf<String?>(null) }
  // Where the keyboard was before the list opened
  var lastOpened by remember { mutableStateOf<String?>(null) }
  val scrollState = rememberScrollState()

  val opened = state.groups.flatMap { it.fields }.find { it.id == openField }
  val list = opened?.control?.asList()
  if (opened != null && list != null) {
    OptionListPage(
      title = opened.label(),
      list = list,
      selected = state.filter.valuesOf(opened.id),
      onSelectedChange = { state.eventSink(FilterUiEvent.Select(opened.id, FieldSelection.Values(it))) },
      onBack = {
        lastOpened = opened.id
        openField = null
      },
      modifier = modifier,
    )
    return
  }

  Column(modifier.fillMaxWidth()) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.padding(start = SheetPadding, end = 12.dp, bottom = 8.dp),
    ) {
      Text(
        text = stringResource(Res.string.sheet_title),
        style = MaterialTheme.typography.titleLarge,
        modifier = Modifier
          .weight(1f)
          .semantics { heading() },
      )
      TextButton(
        onClick = { state.eventSink(FilterUiEvent.Clear) },
        enabled = state.filter.selections.isNotEmpty(),
      ) {
        Text(stringResource(Res.string.sheet_clear_all))
      }
    }
    HorizontalDivider()
    Column(
      verticalArrangement = Arrangement.spacedBy(20.dp),
      modifier = Modifier
        .weight(1f, fill = false)
        .verticalScroll(scrollState)
        .padding(horizontal = SheetPadding, vertical = 20.dp),
    ) {
      fixedFilter?.invoke()
      state.groups.forEachIndexed { index, group ->
        if (index > 0) HorizontalDivider()
        Text(
          text = group.labelKey?.let { LocalGameUi.current.label(Label(it)) }
            ?: stringResource(Res.string.sheet_group_more),
          style = MaterialTheme.typography.labelLarge,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.semantics { heading() },
        )
        group.fields.forEach { field ->
          val focusRequester = remember(field.id) { FocusRequester() }
          FilterFieldControl(
            field = field,
            selection = state.filter.selections[field.id],
            onSelect = { state.eventSink(FilterUiEvent.Select(field.id, it)) },
            onOpenList = { openField = field.id },
            listRowModifier = Modifier.focusRequester(focusRequester),
          )
          if (field.id == lastOpened) {
            LaunchedEffect(Unit) {
              focusRequester.requestFocus()
              lastOpened = null
            }
          }
        }
      }
    }
    Button(
      onClick = onShowResults,
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = SheetPadding, vertical = 12.dp),
    ) {
      Text(stringResource(Res.string.sheet_show_results))
    }
  }
}

internal val SheetPadding = 24.dp

/** A field that the game does not present has only its id. */
@Composable
internal fun FilterField.label(): String = labelKey?.let { LocalGameUi.current.label(Label(it)) } ?: id

internal fun SearchFilter.valuesOf(fieldId: String): Set<String> =
  (selections[fieldId] as? FieldSelection.Values)?.values.orEmpty()
