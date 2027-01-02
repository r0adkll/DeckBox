package app.deckbox.ui.filter.sheet

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.RangeSliderState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import app.deckbox.games.api.ui.LocalGameUi
import deckbox.ui.filter.generated.resources.Res
import deckbox.ui.filter.generated.resources.sheet_any
import deckbox.ui.filter.generated.resources.sheet_range_at_least
import deckbox.ui.filter.generated.resources.sheet_range_at_most
import deckbox.ui.filter.generated.resources.sheet_range_between
import deckbox.ui.filter.generated.resources.sheet_range_maximum
import deckbox.ui.filter.generated.resources.sheet_range_maximum_short
import deckbox.ui.filter.generated.resources.sheet_range_minimum
import deckbox.ui.filter.generated.resources.sheet_range_minimum_short
import deckbox.ui.filter.generated.resources.sheet_selected_count
import deckbox.ui.filter.generated.resources.sheet_text_placeholder
import kotlin.math.roundToInt
import org.jetbrains.compose.resources.stringResource

/**
 * One field with its label. Design 0006, Appendix F.
 *
 * @param onOpenList opens the list of a field that is drawn as a row
 * @param listRowModifier for that row
 */
@Composable
internal fun FilterFieldControl(
  field: FilterField,
  selection: FieldSelection?,
  onSelect: (FieldSelection) -> Unit,
  onOpenList: () -> Unit,
  listRowModifier: Modifier = Modifier,
) {
  val label = field.label()
  val values = (selection as? FieldSelection.Values)?.values.orEmpty()
  when (val control = field.control) {
    is FilterControl.Chips -> Labelled(label) {
      ChipsControl(control.options, values) { onSelect(FieldSelection.Values(control.toggle(values, it))) }
    }

    is FilterControl.Symbols -> Labelled(label) {
      SymbolsControl(control.options, values) { onSelect(FieldSelection.Values(control.toggle(values, it))) }
    }

    is FilterControl.Options, is FilterControl.Expansions -> ListRow(label, values.size, onOpenList, listRowModifier)

    is FilterControl.Range -> {
      val range = selection as? FieldSelection.Range ?: FieldSelection.Range()
      Labelled(label, summary = range.summary()) { RangeControl(label, control.bounds, range, onSelect) }
    }

    FilterControl.Text -> Labelled(label) {
      OutlinedTextField(
        value = (selection as? FieldSelection.Text)?.text.orEmpty(),
        onValueChange = { onSelect(FieldSelection.Text(it)) },
        placeholder = { Text(stringResource(Res.string.sheet_text_placeholder)) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        modifier = Modifier
          .fillMaxWidth()
          .semantics { contentDescription = label },
      )
    }
  }
}

/** [selected] after a tap on [value]. */
internal fun FilterControl.Choice.toggle(selected: Set<String>, value: String): Set<String> = when {
  value in selected -> selected - value
  multiple -> selected + value
  else -> setOf(value)
}

@Composable
private fun Labelled(label: String, summary: String? = null, content: @Composable () -> Unit) {
  Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
      Text(label, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
      if (summary != null) Text(summary, style = MaterialTheme.typography.bodyLarge)
    }
    content()
  }
}

@Composable
private fun ChipsControl(options: List<String>, selected: Set<String>, onToggle: (String) -> Unit) {
  FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    options.forEach { option ->
      FilterChip(
        selected = option in selected,
        onClick = { onToggle(option) },
        label = { Text(option) },
        leadingIcon = if (option in selected) {
          { Icon(Icons.Rounded.Check, contentDescription = null, Modifier.size(FilterChipDefaults.IconSize)) }
        } else {
          null
        },
      )
    }
  }
}

@Composable
private fun SymbolsControl(options: List<String>, selected: Set<String>, onToggle: (String) -> Unit) {
  val colors = MaterialTheme.colorScheme
  FlowRow(
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    options.forEach { option ->
      val isSelected = option in selected
      Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
          .size(48.dp)
          .clip(CircleShape)
          .background(if (isSelected) colors.secondaryContainer else Color.Transparent)
          .border(if (isSelected) 3.dp else 1.dp, if (isSelected) colors.primary else colors.outline, CircleShape)
          .toggleable(value = isSelected, role = Role.Checkbox, onValueChange = { onToggle(option) })
          .semantics { contentDescription = option },
      ) {
        // Named by the option, so the symbol's own name would be read twice
        Box(Modifier.clearAndSetSemantics {}) {
          LocalGameUi.current.Symbol(option, Modifier.size(28.dp))
        }
      }
    }
  }
}

@Composable
private fun ListRow(label: String, count: Int, onClick: () -> Unit, modifier: Modifier = Modifier) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    modifier = modifier
      .fillMaxWidth()
      .clickable(role = Role.Button, onClick = onClick)
      .heightIn(min = 48.dp),
  ) {
    Text(label, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
    if (count == 0) {
      Text(
        text = stringResource(Res.string.sheet_any),
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    } else {
      Text(stringResource(Res.string.sheet_selected_count, count), style = MaterialTheme.typography.bodyLarge)
    }
    Icon(
      imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
      contentDescription = null,
      tint = MaterialTheme.colorScheme.onSurfaceVariant,
    )
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RangeControl(
  label: String,
  bounds: ClosedFloatingPointRange<Double>?,
  range: FieldSelection.Range,
  onSelect: (FieldSelection.Range) -> Unit,
) {
  Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    if (bounds != null) {
      val handles = range.handles(bounds)
      val state = remember(bounds) {
        RangeSliderState(
          startValue = handles.start,
          endValue = handles.endInclusive,
          trackRange = bounds.start.toFloat()..bounds.endInclusive.toFloat(),
        )
      }
      SideEffect { state.moveTo(handles) }
      RangeSlider(
        state = state,
        onValueChange = { onSelect(range.moveHandles(it, bounds)) },
        modifier = Modifier.semantics { contentDescription = label },
      )
    }
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
      val isReversed = range.min != null && range.max != null && range.min > range.max
      NumberField(
        label = stringResource(Res.string.sheet_range_minimum_short),
        description = stringResource(Res.string.sheet_range_minimum, label),
        value = range.min,
        isError = isReversed,
        onValueChange = { onSelect(range.copy(min = it)) },
        modifier = Modifier.weight(1f),
      )
      NumberField(
        label = stringResource(Res.string.sheet_range_maximum_short),
        description = stringResource(Res.string.sheet_range_maximum, label),
        value = range.max,
        isError = isReversed,
        onValueChange = { onSelect(range.copy(max = it)) },
        modifier = Modifier.weight(1f),
      )
    }
  }
}

/** In the order that never puts the start past the end, which the state would not accept. */
@OptIn(ExperimentalMaterial3Api::class)
private fun RangeSliderState.moveTo(handles: ClosedFloatingPointRange<Float>) {
  if (handles.start <= endValue) {
    startValue = handles.start
    endValue = handles.endInclusive
  } else {
    endValue = handles.endInclusive
    startValue = handles.start
  }
}

/** Takes whole numbers, also ones outside the slider. */
@Composable
private fun NumberField(
  label: String,
  description: String,
  value: Double?,
  isError: Boolean,
  onValueChange: (Double?) -> Unit,
  modifier: Modifier = Modifier,
) {
  OutlinedTextField(
    value = value?.toText().orEmpty(),
    onValueChange = { text -> onValueChange(text.filter { it in '0'..'9' }.take(MAX_DIGITS).toDoubleOrNull()) },
    label = { Text(label) },
    isError = isError,
    singleLine = true,
    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
    modifier = modifier.semantics { contentDescription = description },
  )
}

private const val MAX_DIGITS = 6

/** In words, as the sheet and the chip of an applied filter say it. */
@Composable
internal fun FieldSelection.Range.summary(): String {
  val from = min?.toText()
  val to = max?.toText()
  return when {
    from == null && to == null -> stringResource(Res.string.sheet_any)
    from == null -> stringResource(Res.string.sheet_range_at_most, to.orEmpty())
    to == null -> stringResource(Res.string.sheet_range_at_least, from)
    from == to -> from
    else -> stringResource(Res.string.sheet_range_between, from, to)
  }
}

private fun Double.toText(): String = if (this % 1.0 == 0.0) toLong().toString() else toString()

/** Where the slider's handles are. A bound that is open, or beyond the slider, is at its end. */
internal fun FieldSelection.Range.handles(bounds: ClosedFloatingPointRange<Double>): ClosedFloatingPointRange<Float> {
  val start = (min ?: bounds.start).coerceIn(bounds)
  // Typed numbers can be the wrong way round
  val end = (max ?: bounds.endInclusive).coerceIn(bounds).coerceAtLeast(start)
  return start.toFloat()..end.toFloat()
}

/**
 * The range after its handles were moved to [handles]. A handle at the end of the slider is an open bound. One that
 * did not move keeps its bound, which can be a number beyond the slider or between two steps. Design 0006, amendment 2.
 */
internal fun FieldSelection.Range.moveHandles(
  handles: ClosedFloatingPointRange<Float>,
  bounds: ClosedFloatingPointRange<Double>,
): FieldSelection.Range {
  val current = handles(bounds)
  val step = if (bounds.endInclusive - bounds.start > MAX_SINGLE_STEPS) LARGE_STEP else 1
  fun Float.toStep(): Double = ((this / step).roundToInt() * step).toDouble()
  return FieldSelection.Range(
    min = if (handles.start == current.start) min else handles.start.toStep().takeIf { it > bounds.start },
    max = if (handles.endInclusive == current.endInclusive) {
      max
    } else {
      handles.endInclusive.toStep().takeIf { it < bounds.endInclusive }
    },
  )
}

/** A slider with more whole numbers than this moves in tens, because single ones are too close together to hit. */
private const val MAX_SINGLE_STEPS = 100
private const val LARGE_STEP = 10
