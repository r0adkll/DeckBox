package app.deckbox.ui.filter.sheet

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ClearAll
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.changedToDown
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.deckbox.common.compose.widgets.Announcement
import app.deckbox.common.compose.widgets.describe
import app.deckbox.common.compose.widgets.printedText
import app.deckbox.common.compose.widgets.spokenName
import app.deckbox.common.compose.widgets.stringResourceOfName
import app.deckbox.games.api.Label
import app.deckbox.games.api.ui.LocalGameUi
import deckbox.ui.filter.generated.resources.Res
import deckbox.ui.filter.generated.resources.applied_filter
import deckbox.ui.filter.generated.resources.applied_filter_remove
import deckbox.ui.filter.generated.resources.applied_filter_removed
import deckbox.ui.filter.generated.resources.applied_filter_text
import deckbox.ui.filter.generated.resources.applied_filters
import deckbox.ui.filter.generated.resources.applied_filters_cleared
import deckbox.ui.filter.generated.resources.applied_filters_undo
import deckbox.ui.filter.generated.resources.sheet_clear_all
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

/** How high the row is, whether or not there are filters in it. */
private val RowHeight = 48.dp

private val CompactWidth = 600.dp
private const val LARGE_TEXT = 1.3f

/** `Density.fontScale` is public. Lint reports it on the JVM because the interface that declares it is not. */
@Suppress("RestrictedApi")
@Composable
private fun fontScale(): Float = LocalDensity.current.fontScale

/** How a filter was removed, which decides where the focus goes. */
private enum class RemovedBy { Pointer, Key, ScreenReader }

/**
 * What the user filters by, as a row of chips that each remove one filter. Design 0006, section 4, "Applied filters".
 *
 * Without filters the row is empty and keeps its height, so that a screen can take the space away when its content
 * changes. Call it inside a [GameScope][app.deckbox.games.api.ui.GameScope], and [FilterSheet] too, which offers to undo
 * *Clear all*.
 *
 * @param filterButton gets the focus when no filter is left
 * @param onRemove called before the event that removes filters
 */
@Composable
fun AppliedFilters(
  state: FilterUiState,
  filterButton: FocusRequester,
  modifier: Modifier = Modifier,
  onRemove: () -> Unit = {},
) {
  val filters = state.appliedFilters
  val chips = remember(filters.map { it.id }) { filters.map { FocusRequester() } }
  val inputModeManager = LocalInputModeManager.current
  val guard = rememberDoubleTapGuard()
  var removedChips by remember { mutableIntStateOf(0) }

  fun remove(by: RemovedBy, nextFocus: FocusRequester, event: FilterUiEvent) {
    // While the removed one is still there, so that the focus is never lost on the way
    if (by != RemovedBy.Pointer) {
      // Buttons take no focus while a screen is touched, as it is with a screen reader
      if (by == RemovedBy.ScreenReader) inputModeManager.requestInputMode(InputMode.Keyboard)
      nextFocus.requestFocus()
    }
    guard.start()
    onRemove()
    state.eventSink(event)
  }

  BoxWithConstraints(modifier.fillMaxWidth().heightIn(min = RowHeight).ignoreTapsDuring(guard)) {
    Announcement(stringResource(Res.string.applied_filter_removed), occurrence = removedChips)
    if (filters.isEmpty()) return@BoxWithConstraints

    val isIconOnly = maxWidth < CompactWidth && fontScale() > LARGE_TEXT
    val name = stringResource(Res.string.applied_filters)
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.semantics {
        contentDescription = name
        isTraversalGroup = true
      },
    ) {
      BoxWithConstraints(Modifier.weight(1f)) {
        val scrollState = rememberScrollState()
        val visibleWidth = maxWidth
        Row(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.scrollWithWheel(scrollState).horizontalScroll(scrollState),
        ) {
          filters.forEachIndexed { index, filter ->
            key(filter.id) {
              AppliedFilterChip(
                filter = filter,
                maxWidth = visibleWidth,
                onRemove = { by ->
                  removedChips++
                  val nextFocus = chips.getOrNull(index + 1) ?: chips.getOrNull(index - 1) ?: filterButton
                  remove(by, nextFocus, FilterUiEvent.Remove(filter))
                },
                modifier = Modifier.focusRequester(chips[index]),
              )
            }
          }
        }
      }
      if (filters.size > 1) {
        ClearAllButton(isIconOnly, onClear = { by -> remove(by, filterButton, FilterUiEvent.ClearApplied) })
      }
    }
  }
}

@Composable
private fun AppliedFilterChip(
  filter: AppliedFilter,
  maxWidth: Dp,
  onRemove: (RemovedBy) -> Unit,
  modifier: Modifier = Modifier,
) {
  val text = filter.text()
  val description = stringResourceOfName(Res.string.applied_filter_remove, filter.spokenText())
  AssistChip(
    onClick = { onRemove(RemovedBy.Pointer) },
    label = {
      Text(text, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.clearAndSetSemantics {})
    },
    trailingIcon = {
      Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(AssistChipDefaults.IconSize))
    },
    modifier = modifier
      .widthIn(max = maxWidth)
      .removes(PressKeys + DeleteKeys, onRemove)
      .semantics { describe(description) },
  )
}

@Composable
internal fun AppliedFilter.text(): AnnotatedString =
  stringResourceOfName(Res.string.applied_filter, label(), value.text())

/** With the English name of an expansion that has another one. */
@Composable
internal fun AppliedFilter.spokenText(): AnnotatedString {
  val expansion = (value as? AppliedFilter.Value.OfExpansion)?.expansion ?: return text()
  val name = spokenName(expansion.name, expansion.nameEn, expansion.language)
  return stringResourceOfName(Res.string.applied_filter, label(), name)
}

@Composable
private fun AppliedFilter.label(): String = labelKey?.let { LocalGameUi.current.label(Label(it)) } ?: fieldId

@Composable
private fun AppliedFilter.Value.text(): AnnotatedString = when (this) {
  is AppliedFilter.Value.Option -> AnnotatedString(name)
  is AppliedFilter.Value.Range -> AnnotatedString(range.summary())
  is AppliedFilter.Value.Text -> AnnotatedString(stringResource(Res.string.applied_filter_text, text))
  is AppliedFilter.Value.OfExpansion -> when {
    expansion != null -> printedText(expansion.name, expansion.language)
    isLookedUp -> AnnotatedString(id)
    else -> AnnotatedString("…")
  }
}

@Composable
private fun ClearAllButton(isIconOnly: Boolean, onClear: (RemovedBy) -> Unit) {
  val text = stringResource(Res.string.sheet_clear_all)
  val modifier = Modifier.removes(PressKeys, onClear)
  val onClick = { onClear(RemovedBy.Pointer) }
  if (isIconOnly) {
    IconButton(onClick, modifier) { Icon(Icons.Rounded.ClearAll, contentDescription = text) }
  } else {
    TextButton(onClick, modifier) { Text(text, maxLines = 1) }
  }
}

private val PressKeys = setOf(Key.Enter, Key.NumPadEnter, Key.DirectionCenter, Key.Spacebar)
private val DeleteKeys = setOf(Key.Delete, Key.Backspace)

/**
 * For a button that removes filters: tells a key and a screen reader from a tap or click, which is left to the button.
 *
 * It acts when the key goes up. The focus then moves to the next chip, which a held key would otherwise remove too.
 */
@Composable
private fun Modifier.removes(keys: Set<Key>, onRemove: (RemovedBy) -> Unit): Modifier {
  var pressed by remember { mutableStateOf<Key?>(null) }
  return this
    .onFocusChanged { if (!it.hasFocus) pressed = null }
    .onPreviewKeyEvent { event ->
      if (event.key !in keys) return@onPreviewKeyEvent false
      if (event.type == KeyEventType.KeyDown) {
        pressed = event.key
      } else if (event.type == KeyEventType.KeyUp && pressed == event.key) {
        pressed = null
        onRemove(RemovedBy.Key)
      }
      true
    }
    .semantics {
      onClick {
        onRemove(RemovedBy.ScreenReader)
        true
      }
    }
}

/** On desktop a mouse wheel turns up and down only. */
private fun Modifier.scrollWithWheel(state: ScrollState): Modifier = pointerInput(state) {
  awaitPointerEventScope {
    while (true) {
      val event = awaitPointerEvent(PointerEventPass.Initial)
      if (event.type != PointerEventType.Scroll || state.maxValue == 0) continue
      val delta = event.changes.first().scrollDelta
      if (delta.x != 0f || delta.y == 0f) continue
      val _ = state.dispatchRawDelta(delta.y * WheelStep.toPx())
      event.changes.forEach { it.consume() }
    }
  }
}

private val WheelStep = 32.dp

/** Is on for the time in which a second tap belongs to the one before it. */
private class DoubleTapGuard(private val scope: CoroutineScope, private val timeoutMillis: Long) {
  var isOn: Boolean = false
    private set
  private var end: Job? = null

  fun start() {
    isOn = true
    end?.cancel()
    end = scope.launch {
      delay(timeoutMillis)
      isOn = false
    }
  }
}

@Composable
private fun rememberDoubleTapGuard(): DoubleTapGuard {
  val scope = rememberCoroutineScope()
  val timeoutMillis = LocalViewConfiguration.current.doubleTapTimeoutMillis
  return remember(scope, timeoutMillis) { DoubleTapGuard(scope, timeoutMillis) }
}

/** What goes down while [guard] is on reaches nothing in here, also when it goes up later. */
private fun Modifier.ignoreTapsDuring(guard: DoubleTapGuard): Modifier = pointerInput(guard) {
  awaitPointerEventScope {
    while (true) {
      val event = awaitPointerEvent(PointerEventPass.Initial)
      if (guard.isOn) event.changes.filter { it.changedToDown() }.forEach { it.consume() }
    }
  }
}

/** For as long as it is called, which a later change of the filters ends. */
@Composable
internal fun UndoClearSnackbar(hostState: SnackbarHostState, eventSink: (FilterUiEvent) -> Unit) {
  val message = stringResource(Res.string.applied_filters_cleared)
  val undo = stringResource(Res.string.applied_filters_undo)
  val currentEventSink by rememberUpdatedState(eventSink)
  // Resources can take a frame to load, when the text is still blank
  LaunchedEffect(message, undo, hostState) {
    if (message.isEmpty() || undo.isEmpty()) return@LaunchedEffect
    // 10 seconds, or longer if the system's accessibility settings ask for it
    val result = hostState.showSnackbar(message, actionLabel = undo, duration = SnackbarDuration.Long)
    currentEventSink(
      if (result == SnackbarResult.ActionPerformed) FilterUiEvent.UndoClear else FilterUiEvent.UndoExpired,
    )
  }
}
