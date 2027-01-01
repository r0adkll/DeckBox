package app.deckbox.ui.pricing

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.deckbox.core.coroutines.LoadState
import app.deckbox.core.pricing.Money
import deckbox.ui.pricing.generated.resources.Res
import deckbox.ui.pricing.generated.resources.prices_near_mint_market
import deckbox.ui.pricing.generated.resources.prices_none_for_card
import deckbox.ui.pricing.generated.resources.prices_none_for_variant
import deckbox.ui.pricing.generated.resources.prices_not_loaded
import deckbox.ui.pricing.generated.resources.prices_other_variants
import deckbox.ui.pricing.generated.resources.prices_title
import org.jetbrains.compose.resources.stringResource

/**
 * The raw prices of a card, one variant at a time. Design 0004, sections 2 and 3.
 *
 * @param onRetry fetches prices that are not stored again, after a failure
 * @param onRefresh fetches stored prices again, which costs credits; see [RefreshOffer]
 * @param onOpenSettings opens the settings page with the daily credit limit. Null where settings does not list it
 * @param connectScrydex takes the place of the whole card when nothing is stored and there is no Scrydex key
 */
@Composable
fun PriceCard(
  state: PriceCardState,
  onSelectVariant: (String) -> Unit,
  onRetry: () -> Unit,
  onRefresh: () -> Unit,
  onOpenSettings: (() -> Unit)?,
  connectScrydex: @Composable () -> Unit,
  modifier: Modifier = Modifier,
) {
  if (state.refresh == RefreshOffer.NoKey && !state.hasStoredPrices) {
    Box(modifier) { connectScrydex() }
    return
  }

  PriceSurface(modifier) {
    val prices = state.prices.dataOrNull
    FlowRow(
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalArrangement = Arrangement.spacedBy(8.dp),
      itemVerticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.fillMaxWidth(),
    ) {
      SurfaceTitle(stringResource(Res.string.prices_title))
      if (prices != null) PriceDateLabel(prices.checkedAt, prices.stale)
    }
    if (state.variants.size > 1 && state.hasStoredPrices) {
      VariantSelector(state.variants, state.selectedVariant, onSelectVariant)
    }
    when {
      prices != null -> {
        StoredPrices(prices, otherVariantsHavePrices = state.variants.any { it.hasPrices })
        if (state.isRefreshing) {
          RefreshProgress()
        } else {
          RefreshControl(state.refresh, isEstimate = false, explains = true, onOpenSettings != null, onRefresh)
        }
      }
      // Another variant has prices, and this one's cannot be fetched
      state.refresh == RefreshOffer.NoKey -> BodyText(stringResource(Res.string.prices_not_loaded))
      state.isNotAskedFor && state.refresh is RefreshOffer.Offered -> {
        BodyText(stringResource(Res.string.prices_not_loaded))
        RefreshControl(state.refresh, isEstimate = false, explains = false, onOpenSettings != null, onRefresh)
      }
      state.prices is LoadState.Error -> FailedLoad(
        offer = state.refresh,
        isEstimate = false,
        suggestsConnection = true,
        isMissing = state.isMissing,
        onRetry = onRetry,
        onOpenSettings = onOpenSettings,
      )
      else -> Skeleton {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
          SkeletonBar(110.dp, style = MaterialTheme.typography.headlineMedium)
          SkeletonBar(150.dp, style = MaterialTheme.typography.bodySmall)
        }
        RawPriceTableSkeleton()
      }
    }
  }
}

@Composable
private fun StoredPrices(prices: VariantPrices, otherVariantsHavePrices: Boolean) {
  if (prices.rows.isEmpty()) {
    HeadlineAmount(null)
    if (otherVariantsHavePrices) {
      Column {
        BodyText(stringResource(Res.string.prices_none_for_variant))
        BodyText(stringResource(Res.string.prices_other_variants))
      }
    } else {
      BodyText(stringResource(Res.string.prices_none_for_card))
    }
  } else {
    NearMintPrice(prices.nearMint)
    RawPriceTable(prices.rows)
  }
}

@Composable
private fun NearMintPrice(money: Money?) = Column {
  HeadlineAmount(money)
  QuietText(stringResource(Res.string.prices_near_mint_market))
}
