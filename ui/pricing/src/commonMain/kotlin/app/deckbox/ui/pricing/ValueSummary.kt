package app.deckbox.ui.pricing

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.deckbox.core.pricing.Subtotal
import app.deckbox.core.pricing.Valuation
import deckbox.ui.pricing.generated.resources.Res
import deckbox.ui.pricing.generated.resources.prices_loading
import deckbox.ui.pricing.generated.resources.prices_not_loaded
import deckbox.ui.pricing.generated.resources.value_all_priced
import deckbox.ui.pricing.generated.resources.value_at_least
import deckbox.ui.pricing.generated.resources.value_cards
import deckbox.ui.pricing.generated.resources.value_method
import deckbox.ui.pricing.generated.resources.value_missing
import deckbox.ui.pricing.generated.resources.value_not_combined
import deckbox.ui.pricing.generated.resources.value_not_loaded
import deckbox.ui.pricing.generated.resources.value_stale
import deckbox.ui.pricing.generated.resources.value_unpriced
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/**
 * What a deck or booster pack is worth. Design 0004, section 4 and Appendix B.
 *
 * @param title such as "Deck value"
 * @param onRetry repeats a refresh that failed
 * @param onRefresh fetches the prices of every card, which costs credits; see [RefreshOffer]
 * @param onOpenSettings opens the settings page with the daily credit limit. Null where settings does not list it
 * @param connectScrydex takes the place of the summary when nothing is stored and nothing can be fetched: there is no
 * Scrydex key, this build has no catalog, or today's credit limit is reached
 */
@Composable
fun ValueSummary(
  title: String,
  state: ValueState,
  onRetry: () -> Unit,
  onRefresh: () -> Unit,
  onOpenSettings: (() -> Unit)?,
  connectScrydex: @Composable () -> Unit,
  modifier: Modifier = Modifier,
) {
  val valuation = state.storedValuation
  if (state.isNothingStored && state.isBlocked) {
    Box(modifier) { connectScrydex() }
    return
  }

  PriceSurface(modifier) {
    SurfaceTitle(title)
    when {
      valuation != null -> StoredValue(valuation, state, onOpenSettings != null, onRetry, onRefresh)
      state.refresh == RefreshState.Failed -> FailedLoad(
        offer = state.offer,
        isEstimate = true,
        suggestsConnection = false,
        onRetry = onRetry,
        onOpenSettings = onOpenSettings,
      )
      // Where refreshing is automatic it is about to start
      state.refresh == RefreshState.Running || state.offer == RefreshOffer.None -> Skeleton {
        SkeletonBar(120.dp, style = MaterialTheme.typography.headlineMedium)
        SkeletonBar(180.dp, style = MaterialTheme.typography.bodySmall)
        SkeletonBar(140.dp, style = MaterialTheme.typography.bodyMedium)
      }
      else -> {
        BodyText(stringResource(Res.string.prices_not_loaded))
        RefreshControl(state.offer, isEstimate = true, explains = false, onOpenSettings != null, onRefresh)
      }
    }
    if (valuation == null) state.valuation?.let { MissingCards(it) }
  }
}

@Composable
private fun StoredValue(
  valuation: Valuation,
  state: ValueState,
  canOpenSettings: Boolean,
  onRetry: () -> Unit,
  onRefresh: () -> Unit,
) {
  val isPartlyLoaded = valuation.notLoadedCards > 0
  Subtotals(valuation)
  Column {
    QuietText(stringResource(Res.string.value_method))
    if (valuation.subtotals.size > 1) QuietText(stringResource(Res.string.value_not_combined))
  }
  Column {
    Coverage(valuation)
    // Without this line, a refresh that the user asked for in direct mode would only make its button go away
    val isAskedFor = state.offer != RefreshOffer.None
    if (state.refresh == RefreshState.Running && (isPartlyLoaded || isAskedFor)) {
      BodyText(stringResource(Res.string.prices_loading))
    }
  }
  when {
    state.refresh == RefreshState.Running -> Unit
    // With every card loaded a failure is silent: the date says how old the prices are
    state.refresh == RefreshState.Failed && isPartlyLoaded && state.offer.allowsRetry ->
      RetryButton(state.offer, isEstimate = true, onRetry)
    else -> RefreshControl(state.offer, isEstimate = true, explains = false, canOpenSettings, onRefresh)
  }
}

private val RefreshOffer.allowsRetry: Boolean
  get() = when (this) {
    RefreshOffer.None, is RefreshOffer.Offered -> true
    is RefreshOffer.LimitReached, RefreshOffer.NoKey -> false
  }

/** One node per currency, so that no screen reader reads them as one sum. */
@Composable
private fun Subtotals(valuation: Valuation) {
  if (valuation.subtotals.isEmpty()) {
    HeadlineAmount(null)
    return
  }
  FlowRow(
    horizontalArrangement = Arrangement.spacedBy(24.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    valuation.subtotals.forEach { subtotal ->
      SubtotalAmount(
        subtotal = subtotal,
        isPartial = valuation.pricedCards < valuation.cards,
        showsCards = valuation.subtotals.size > 1,
      )
    }
  }
}

@Composable
private fun SubtotalAmount(subtotal: Subtotal, isPartial: Boolean, showsCards: Boolean) {
  Column(Modifier.semantics(mergeDescendants = true) {}) {
    if (isPartial) QuietText(stringResource(Res.string.value_at_least))
    HeadlineAmount(subtotal.money)
    if (showsCards) QuietText(pluralStringResource(Res.plurals.value_cards, subtotal.cards, subtotal.cards))
  }
}

/** Which copies the subtotals leave out, and how old the prices are. */
@Composable
private fun Coverage(valuation: Valuation) {
  val total = valuation.cards
  if (valuation.pricedCards == total && total > 0 && valuation.subtotals.size == 1) {
    BodyText(pluralStringResource(Res.plurals.value_all_priced, total, total))
  }
  if (valuation.unpricedCards > 0) {
    BodyText(pluralStringResource(Res.plurals.value_unpriced, valuation.unpricedCards, valuation.unpricedCards, total))
  }
  if (valuation.notLoadedCards > 0) {
    BodyText(pluralStringResource(Res.plurals.value_not_loaded, valuation.notLoadedCards, valuation.notLoadedCards))
  }
  MissingCards(valuation)
  val oldest = valuation.oldestPriceAt
  if (valuation.stalePrices > 0 && oldest != null) {
    val date = LocalPriceFormats.current.date(oldest)
    BodyText(pluralStringResource(Res.plurals.value_stale, valuation.stalePrices, valuation.stalePrices, date))
  }
}

/** Cards that the catalog reported missing, so that no refresh brings them. Design 0004, amendment 3. */
@Composable
private fun MissingCards(valuation: Valuation) {
  val missing = valuation.missingCards
  if (missing > 0) BodyText(pluralStringResource(Res.plurals.value_missing, missing, missing, valuation.cards))
}

private val Valuation.cards: Int get() = pricedCards + unpricedCards + notLoadedCards + missingCards
