package app.deckbox.common.compose.widgets

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.ImmutableList

/** What a segment needs beside its label: its padding, and the mark of the selected one. */
private val SegmentSpace = 24.dp + 26.dp

/**
 * A switch between a few options of which one is always selected, such as the text switch of card detail. Design 0006,
 * section 8.
 *
 * It is as wide as its labels need. When that is more than there is room for, as with large text, the options are
 * stacked. The selected one has a mark and a bold label as well as a colour.
 *
 * @param name what is chosen, read out by screen readers
 * @param label keep its language, if it is in another one than the app's
 */
@Composable
fun <T> ChoiceSwitch(
  name: String,
  options: ImmutableList<T>,
  selected: T,
  onSelect: (T) -> Unit,
  label: @Composable (T) -> AnnotatedString,
  modifier: Modifier = Modifier,
) {
  val labels = options.map { label(it) }
  val style = MaterialTheme.typography.labelLarge
  val textMeasurer = rememberTextMeasurer()
  val segmentWidth = with(LocalDensity.current) {
    labels.maxOf { textMeasurer.measure(it, style.copy(fontWeight = FontWeight.Bold), maxLines = 1).size.width }.toDp()
  } + SegmentSpace
  val group = Modifier.semantics { contentDescription = name }

  @Composable
  fun Label(index: Int) = Text(
    text = labels[index],
    style = style,
    fontWeight = if (options[index] == selected) FontWeight.Bold else null,
  )

  BoxWithConstraints(modifier) {
    val width = segmentWidth * options.size
    if (width <= maxWidth) {
      SingleChoiceSegmentedButtonRow(group.width(width)) {
        options.forEachIndexed { index, option ->
          SegmentedButton(
            selected = option == selected,
            onClick = { onSelect(option) },
            shape = SegmentedButtonDefaults.itemShape(index, options.size),
            label = { Label(index) },
          )
        }
      }
    } else {
      Column(group.fillMaxWidth().selectableGroup()) {
        options.forEachIndexed { index, option ->
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
              .fillMaxWidth()
              .selectable(option == selected, role = Role.RadioButton, onClick = { onSelect(option) })
              .heightIn(min = 48.dp),
          ) {
            RadioButton(selected = option == selected, onClick = null)
            Label(index)
          }
        }
      }
    }
  }
}
