package app.deckbox.ui.pricing

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import deckbox.ui.pricing.generated.resources.Res
import deckbox.ui.pricing.generated.resources.column_condition
import deckbox.ui.pricing.generated.resources.column_low
import deckbox.ui.pricing.generated.resources.column_market
import kotlinx.collections.immutable.ImmutableList
import org.jetbrains.compose.resources.stringResource

/**
 * Raw prices by condition, from near mint to damaged, however [rows] are ordered. Rows of one condition, which are in
 * different currencies, keep their order. Design 0004, sections 2 and 7.
 *
 * With large text, or amounts too long for their columns, each condition is above its labelled amounts.
 */
@Composable
internal fun RawPriceTable(rows: ImmutableList<RawRow>, modifier: Modifier = Modifier) {
  val formats = LocalPriceFormats.current
  val measurer = rememberTextMeasurer()
  val amountStyle = MaterialTheme.typography.bodyMedium
  val marketStyle = amountStyle.copy(fontWeight = FontWeight.Bold)
  val widest = rows
    .flatMap { listOfNotNull(it.market, it.low) }
    .maxOfOrNull { measurer.measure(formats.money(it), marketStyle, maxLines = 1).size.width } ?: 0

  PriceTable(with(LocalDensity.current) { widest.toDp() }, modifier) { columns ->
    if (columns != null) {
      PriceTableRow(
        columns = columns,
        condition = { QuietText(stringResource(Res.string.column_condition)) },
        market = { QuietText(stringResource(Res.string.column_market)) },
        low = { QuietText(stringResource(Res.string.column_low)) },
      )
    }
    rows.sortedBy { conditionRank(it.condition) }.forEach { row ->
      PriceTableRow(
        columns = columns,
        condition = { BodyText(conditionLabel(row.condition)) },
        market = { Amount(row.market, style = marketStyle) },
        low = { Amount(row.low, style = amountStyle) },
      )
    }
  }
}

/** The bars of a table of every condition. */
@Composable
internal fun RawPriceTableSkeleton(modifier: Modifier = Modifier) = PriceTable(SkeletonAmount, modifier) { columns ->
  val bar = @Composable { width: Dp -> SkeletonBar(width, style = MaterialTheme.typography.bodyMedium) }
  repeat(SKELETON_ROWS) {
    PriceTableRow(
      columns = columns,
      condition = { bar(110.dp) },
      market = { bar(SkeletonAmount) },
      low = { bar(SkeletonAmount) },
      isLabelled = false,
    )
  }
}

/** @param rows is given the width of an amount's column, or null when the rows are stacked */
@Composable
private fun PriceTable(widestAmount: Dp, modifier: Modifier, rows: @Composable (Dp?) -> Unit) {
  BoxWithConstraints(modifier) {
    val fontScale = fontScale()
    val column = max(widestAmount, NarrowestAmount * fontScale)
    val fits = maxWidth - (column + ColumnGap) * 2 >= NarrowestCondition * fontScale
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
      HorizontalDivider()
      rows(column.takeIf { fits && fontScale <= STACKED_ABOVE })
    }
  }
}

/** One node, read as the condition and then its amounts. */
@Composable
private fun PriceTableRow(
  columns: Dp?,
  condition: @Composable () -> Unit,
  market: @Composable () -> Unit,
  low: @Composable () -> Unit,
  isLabelled: Boolean = true,
) {
  val row = Modifier
    .fillMaxWidth()
    .semantics(mergeDescendants = true) {}
  if (columns == null) {
    Column(row) {
      condition()
      FlowRow(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        StackedValue(stringResource(Res.string.column_market).takeIf { isLabelled }, market)
        StackedValue(stringResource(Res.string.column_low).takeIf { isLabelled }, low)
      }
    }
  } else {
    Row(row, horizontalArrangement = Arrangement.spacedBy(ColumnGap)) {
      val amount = Modifier.width(columns).alignByBaseline()
      Column(Modifier.weight(1f).alignByBaseline()) { condition() }
      Column(amount, horizontalAlignment = Alignment.End) { market() }
      Column(amount, horizontalAlignment = Alignment.End) { low() }
    }
  }
}

@Composable
private fun StackedValue(label: String?, value: @Composable () -> Unit) {
  // A long amount goes below its label
  FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
    if (label != null) QuietText(label, Modifier.alignByBaseline())
    Column(Modifier.alignByBaseline()) { value() }
  }
}

private val ColumnGap = 12.dp
private val SkeletonAmount = 56.dp

/** Room for the column's heading, at a font scale of 1. */
private val NarrowestAmount = 56.dp

/** Room for the longest word of a condition, "Moderately", at a font scale of 1. */
private val NarrowestCondition = 80.dp
private const val STACKED_ABOVE = 1.3f
private const val SKELETON_ROWS = 5
