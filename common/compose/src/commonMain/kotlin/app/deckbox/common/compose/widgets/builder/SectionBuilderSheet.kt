package app.deckbox.common.compose.widgets.builder

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ShortText
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.deckbox.common.compose.icons.filled.Cards
import app.deckbox.common.compose.widgets.builder.composables.BuilderTextField
import app.deckbox.games.api.DeckCounter
import app.deckbox.games.api.Label
import deckbox.common.compose.generated.resources.Res
import deckbox.common.compose.generated.resources.builder_counter_total
import deckbox.common.compose.generated.resources.builder_issues
import deckbox.common.compose.generated.resources.builder_name
import deckbox.common.compose.generated.resources.builder_not_checked
import kotlinx.collections.immutable.ImmutableList
import org.jetbrains.compose.resources.stringResource

private val HeaderPadding = 32.dp
private val HeaderLineHeight = 24.sp
private val CounterShape = RoundedCornerShape(50)

/** The height of the part of the sheet that always shows: 56 dp, and more with larger text. */
@Composable
internal fun builderSheetHeaderHeight(): Dp =
  HeaderPadding + with(LocalDensity.current) { HeaderLineHeight.toPx().toDp() }.coerceAtLeast(24.dp)

/** The content of the sheet of a [SectionBuilder], whose parameters these are. */
@Composable
internal fun ColumnScope.SectionBuilderSheet(
  total: Int,
  counters: ImmutableList<DeckCounter>,
  slots: BuilderSlots,
  mark: BuilderMark?,
  format: Label?,
  name: TextFieldValue,
  onNameChange: (TextFieldValue) -> Unit,
  nameFocusRequester: FocusRequester,
  onHeaderClick: () -> Unit,
  content: @Composable ColumnScope.() -> Unit,
) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    modifier = Modifier
      .fillMaxWidth()
      .height(builderSheetHeaderHeight())
      .clickable(onClick = onHeaderClick)
      .padding(horizontal = 16.dp),
  ) {
    if (mark != null) {
      Icon(
        Icons.Rounded.ErrorOutline,
        contentDescription = stringResource(
          when (mark) {
            BuilderMark.Problems -> Res.string.builder_issues
            BuilderMark.Unchecked -> Res.string.builder_not_checked
          },
        ),
        tint = MaterialTheme.colorScheme.error,
      )
    }
    Text(
      text = format?.let { slots.label(it).uppercase() }.orEmpty(),
      style = MaterialTheme.typography.titleMedium,
      fontWeight = FontWeight.SemiBold,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
      modifier = Modifier.weight(1f),
    )
    Counters(total, counters, slots)
  }

  Column(
    Modifier
      .padding(vertical = 16.dp)
      .focusGroup()
      .verticalScroll(rememberScrollState()),
  ) {
    BuilderTextField(icon = { Icon(Icons.AutoMirrored.Rounded.ShortText, contentDescription = null) }) {
      TextField(
        value = name,
        onValueChange = onNameChange,
        label = { Text(stringResource(Res.string.builder_name)) },
        modifier = Modifier
          .fillMaxWidth()
          .focusRequester(nameFocusRequester),
      )
    }
    Spacer(Modifier.height(16.dp))
    content()
  }
  Spacer(Modifier.windowInsetsBottomHeight(WindowInsets.navigationBars))
}

/** The number of cards. A tap also shows the game's [counters]. */
@Composable
private fun Counters(total: Int, counters: ImmutableList<DeckCounter>, slots: BuilderSlots) {
  var isExpanded by remember { mutableStateOf(false) }
  CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSecondaryContainer) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      modifier = Modifier
        .background(MaterialTheme.colorScheme.secondaryContainer, CounterShape)
        .border(1.dp, LocalContentColor.current, CounterShape)
        .clip(CounterShape)
        .clickable { isExpanded = !isExpanded }
        .padding(horizontal = 16.dp, vertical = 8.dp)
        .animateContentSize(),
    ) {
      if (isExpanded) {
        // Scrolls when large text leaves no room, so that the total always shows
        Row(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier
            .weight(1f, fill = false)
            .horizontalScroll(rememberScrollState()),
        ) {
          counters.forEach { counter ->
            val label = slots.label(counter.label)
            Counter(counter.count, label) {
              val symbol = counter.symbol
              if (symbol != null) slots.symbol(symbol, Modifier) else CounterText(label)
            }
          }
        }
      }
      Counter(total, stringResource(Res.string.builder_counter_total)) {
        Icon(Icons.Filled.Cards, contentDescription = null)
      }
    }
  }
}

@Composable
private fun Counter(count: Int, description: String, icon: @Composable () -> Unit) {
  Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
    Box(Modifier.clearAndSetSemantics { contentDescription = description }) { icon() }
    CounterText(count.toString())
  }
}

@Composable
private fun CounterText(text: String) {
  Text(text, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1)
}
