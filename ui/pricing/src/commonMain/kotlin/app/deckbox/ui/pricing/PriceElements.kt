package app.deckbox.ui.pricing

import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.deckbox.core.pricing.Money
import deckbox.ui.pricing.generated.resources.Res
import deckbox.ui.pricing.generated.resources.limit_change
import deckbox.ui.pricing.generated.resources.limit_reached
import deckbox.ui.pricing.generated.resources.open_settings
import deckbox.ui.pricing.generated.resources.prices_card_missing
import deckbox.ui.pricing.generated.resources.prices_check_connection
import deckbox.ui.pricing.generated.resources.prices_loading
import deckbox.ui.pricing.generated.resources.prices_unavailable
import deckbox.ui.pricing.generated.resources.refresh_about_cost
import deckbox.ui.pricing.generated.resources.refresh_cost
import deckbox.ui.pricing.generated.resources.refresh_never_automatic
import deckbox.ui.pricing.generated.resources.refresh_uses_credits
import deckbox.ui.pricing.generated.resources.retry
import deckbox.ui.pricing.generated.resources.retry_about_cost
import deckbox.ui.pricing.generated.resources.retry_cost
import deckbox.ui.pricing.generated.resources.spoken_loading
import deckbox.ui.pricing.generated.resources.spoken_no_price
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** The outlined card that every state of a price surface is in. */
@Composable
internal fun PriceSurface(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
  OutlinedCard(modifier) {
    Column(
      verticalArrangement = Arrangement.spacedBy(12.dp),
      modifier = Modifier
        .fillMaxWidth()
        .padding(16.dp),
    ) {
      content()
    }
  }
}

@Composable
internal fun SurfaceTitle(text: String, modifier: Modifier = Modifier) = Text(
  text = text,
  style = MaterialTheme.typography.titleMedium,
  modifier = modifier.semantics { heading() },
)

/**
 * An amount, or a dash that is read as "no price" when there is none.
 *
 * It stays on one line, drawn smaller if it has to be. Part of an amount reads as another amount.
 */
@Composable
internal fun Amount(money: Money?, style: TextStyle, modifier: Modifier = Modifier) {
  if (money != null) {
    Text(
      text = LocalPriceFormats.current.money(money),
      style = style,
      maxLines = 1,
      autoSize = TextAutoSize.StepBased(minFontSize = 6.sp, maxFontSize = style.fontSize, stepSize = 1.sp),
      modifier = modifier,
    )
  } else {
    val spoken = stringResource(Res.string.spoken_no_price)
    Text(
      text = "—",
      style = style,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      // Text and not a content description, which some screen readers read instead of the rest of its table row
      modifier = modifier.clearAndSetSemantics { text = AnnotatedString(spoken) },
    )
  }
}

/** The one or two amounts that a surface is about. */
@Composable
internal fun HeadlineAmount(money: Money?, modifier: Modifier = Modifier) = Amount(
  money = money,
  style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
  modifier = modifier,
)

@Composable
internal fun BodyText(text: String, modifier: Modifier = Modifier) =
  Text(text, modifier, style = MaterialTheme.typography.bodyMedium)

@Composable
internal fun QuietText(text: String, modifier: Modifier = Modifier) = Text(
  text = text,
  style = MaterialTheme.typography.bodySmall,
  color = MaterialTheme.colorScheme.onSurfaceVariant,
  modifier = modifier,
)

/** Draws the grey bars of [content], and is read as "Loading prices" once. */
@Composable
internal fun Skeleton(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
  val spoken = stringResource(Res.string.spoken_loading)
  Column(
    verticalArrangement = Arrangement.spacedBy(12.dp),
    modifier = modifier.clearAndSetSemantics {
      contentDescription = spoken
      liveRegion = LiveRegionMode.Polite
    },
  ) {
    content()
  }
}

/** A grey bar as high as a line of [style]. */
@Composable
internal fun SkeletonBar(width: Dp, style: TextStyle, modifier: Modifier = Modifier) {
  Box(modifier.width(width)) {
    Text("", style = style)
    Box(
      Modifier
        .matchParentSize()
        .padding(vertical = 3.dp)
        .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(4.dp)),
    )
  }
}

@Composable
private fun PriceButton(text: String, onClick: () -> Unit, enabled: Boolean = true) {
  val interactionSource = remember { MutableInteractionSource() }
  OutlinedButton(
    onClick = onClick,
    enabled = enabled,
    interactionSource = interactionSource,
    border = focusRing(interactionSource) ?: ButtonDefaults.outlinedButtonBorder(enabled),
    colors = ButtonDefaults.outlinedButtonColors(
      contentColor = MaterialTheme.colorScheme.primary,
      // The defaults are too faint to read
      disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
      disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
    ),
  ) {
    Text(text)
  }
}

/**
 * The refresh button of desktop direct mode, or nothing when none is offered. At the daily limit it is disabled and
 * says why. Design 0004, section 3.
 *
 * @param isEstimate whether the cost is an estimate, as it is for more than one card
 * @param explains whether to say that prices are only refreshed on request, and what that uses
 */
@Composable
internal fun RefreshControl(
  offer: RefreshOffer,
  isEstimate: Boolean,
  explains: Boolean,
  canOpenSettings: Boolean,
  onRefresh: () -> Unit,
) {
  val credits = when (offer) {
    is RefreshOffer.Offered -> offer.credits
    is RefreshOffer.LimitReached -> offer.credits
    RefreshOffer.None, RefreshOffer.NoKey -> return
  }
  val isAllowed = offer is RefreshOffer.Offered
  val label = if (isEstimate) Res.plurals.refresh_about_cost else Res.plurals.refresh_cost
  Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
    PriceButton(pluralStringResource(label, credits, credits), onRefresh, enabled = isAllowed)
    if (!isAllowed) {
      QuietText(stringResource(Res.string.limit_reached))
      if (canOpenSettings) QuietText(stringResource(Res.string.limit_change))
    } else if (explains) {
      QuietText(stringResource(Res.string.refresh_never_automatic))
      QuietText(stringResource(Res.string.refresh_uses_credits))
    }
  }
}

/** Takes the place of the refresh button while the refresh runs, and is as high as the button. */
@Composable
internal fun RefreshProgress(modifier: Modifier = Modifier) {
  Row(
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalAlignment = Alignment.CenterVertically,
    modifier = modifier.heightIn(min = 48.dp),
  ) {
    CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
    BodyText(
      text = stringResource(Res.string.prices_loading),
      modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
    )
  }
}

/** Repeats a failed fetch. Where that costs credits, it says how many. */
@Composable
internal fun RetryButton(offer: RefreshOffer, isEstimate: Boolean, onRetry: () -> Unit) {
  val credits = (offer as? RefreshOffer.Offered)?.credits
  val label = if (isEstimate) Res.plurals.retry_about_cost else Res.plurals.retry_cost
  PriceButton(
    text = if (credits == null) stringResource(Res.string.retry) else pluralStringResource(label, credits, credits),
    onClick = onRetry,
  )
}

/**
 * What takes the place of prices that are not stored and could not be fetched. At the daily limit another try would
 * fail too, so it leads to Settings instead. Design 0004, section 3.
 *
 * @param isMissing whether the catalog answered that it does not have the card, so that nothing is wrong with the
 * connection
 */
@Composable
internal fun FailedLoad(
  offer: RefreshOffer,
  isEstimate: Boolean,
  suggestsConnection: Boolean,
  onRetry: () -> Unit,
  onOpenSettings: (() -> Unit)?,
  isMissing: Boolean = false,
) {
  if (offer is RefreshOffer.LimitReached) {
    BodyText(stringResource(Res.string.limit_reached))
    if (onOpenSettings != null) PriceButton(stringResource(Res.string.open_settings), onOpenSettings)
    return
  }
  if (isMissing) {
    BodyText(
      text = stringResource(Res.string.prices_card_missing),
      // It appears in place of something that was loading
      modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
    )
  } else {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
      BodyText(stringResource(Res.string.prices_unavailable))
      if (suggestsConnection) QuietText(stringResource(Res.string.prices_check_connection))
    }
  }
  RetryButton(offer, isEstimate, onRetry)
}
