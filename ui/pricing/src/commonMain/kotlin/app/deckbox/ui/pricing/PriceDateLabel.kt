package app.deckbox.ui.pricing

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import app.deckbox.common.compose.format.DateLength
import deckbox.ui.pricing.generated.resources.Res
import deckbox.ui.pricing.generated.resources.prices_checked
import deckbox.ui.pricing.generated.resources.spoken_stale
import kotlin.time.Instant
import org.jetbrains.compose.resources.stringResource

/**
 * "Checked 21 Dec", always the date itself. Quiet text, or an outlined chip with a clock when [stale]. Design 0004,
 * section 2.
 */
@Composable
internal fun PriceDateLabel(checkedAt: Instant, stale: Boolean, modifier: Modifier = Modifier) {
  val formats = LocalPriceFormats.current
  val label = stringResource(Res.string.prices_checked, formats.date(checkedAt))
  if (!stale) {
    QuietText(label, modifier)
    return
  }

  val spoken = stringResource(Res.string.spoken_stale, formats.date(checkedAt, DateLength.Long))
  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(6.dp),
    modifier = modifier
      .clearAndSetSemantics { contentDescription = spoken }
      .border(BorderStroke(1.dp, MaterialTheme.colorScheme.outline), CircleShape)
      .padding(horizontal = 10.dp, vertical = 4.dp),
  ) {
    Icon(
      Icons.Outlined.Schedule,
      contentDescription = null,
      modifier = Modifier.size(14.dp * fontScale()),
    )
    Text(label, style = MaterialTheme.typography.bodySmall)
  }
}
