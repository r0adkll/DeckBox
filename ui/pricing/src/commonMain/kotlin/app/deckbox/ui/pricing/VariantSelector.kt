package app.deckbox.ui.pricing

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import deckbox.ui.pricing.generated.resources.Res
import deckbox.ui.pricing.generated.resources.spoken_variant
import kotlin.math.roundToInt
import kotlinx.collections.immutable.ImmutableList
import org.jetbrains.compose.resources.stringResource

/** One chip per variant, in the order given, in a row that scrolls to the selected one. Design 0004, sections 2 and 7. */
@Composable
internal fun VariantSelector(
  variants: ImmutableList<VariantOption>,
  selected: String,
  onSelect: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val scrollState = rememberScrollState()
  // Where the selected chip is in the row. It changes once more when a label takes a frame to load.
  var selectedChip by remember { mutableStateOf(IntRange.EMPTY) }
  // Not bringIntoView, which would scroll the screen to this row too
  LaunchedEffect(selectedChip) {
    val shown = scrollState.value..scrollState.value + scrollState.viewportSize
    when {
      selectedChip.isEmpty() -> Unit
      selectedChip.first < shown.first -> scrollState.scrollTo(selectedChip.first)
      selectedChip.last > shown.last -> scrollState.scrollTo(selectedChip.last - scrollState.viewportSize)
    }
  }
  Row(
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    modifier = modifier
      .horizontalScroll(scrollState)
      .selectableGroup(),
  ) {
    variants.forEachIndexed { index, variant ->
      val label = variantLabel(variant.name)
      val spoken = stringResource(Res.string.spoken_variant, label, index + 1, variants.size)
      val isSelected = variant.name == selected
      val interactionSource = remember { MutableInteractionSource() }
      FilterChip(
        selected = isSelected,
        interactionSource = interactionSource,
        border = focusRing(interactionSource)
          ?: FilterChipDefaults.filterChipBorder(enabled = true, selected = isSelected),
        onClick = { onSelect(variant.name) },
        label = { Text(label, Modifier.clearAndSetSemantics { contentDescription = spoken }) },
        modifier = Modifier
          .onPlaced {
            val start = it.positionInParent().x.roundToInt()
            if (isSelected) selectedChip = start..start + it.size.width
          }
          .semantics { role = Role.RadioButton },
      )
    }
  }
}
