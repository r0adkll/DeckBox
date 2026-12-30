package app.deckbox.features.cards.ui.composables

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.deckbox.common.compose.CurrencyFormatter
import app.deckbox.core.CurrencyType
import app.deckbox.core.extensions.readableFormat
import app.deckbox.core.model.Card
import deckbox.features.cards.ui.generated.resources.Res
import deckbox.features.cards.ui.generated.resources.one_day_avg
import deckbox.features.cards.ui.generated.resources.price_trend
import deckbox.features.cards.ui.generated.resources.seven_day_avg
import deckbox.features.cards.ui.generated.resources.thirty_day_avg
import org.jetbrains.compose.resources.stringResource

@Composable
fun CardMarketPriceCard(
  cardMarket: Card.CardMarket,
  onBuyClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  OutlinedCard(
    modifier = modifier,
  ) {
    PricingHeader(
      title = "Cardmarket",
      lastUpdated = "Last updated @ ${cardMarket.updatedAt.readableFormat}",
      onBuyClick = onBuyClick,
    )

    cardMarket.prices?.let { prices ->
      Row(
        modifier = Modifier
          .padding(
            start = 16.dp,
            end = 16.dp,
            bottom = 16.dp,
          ),
      ) {
        prices.trendPrice?.let { trend ->
          PriceUnit(
            label = stringResource(Res.string.price_trend),
            price = { Text(CurrencyFormatter.format(trend, CurrencyType.EUR)) },
            modifier = Modifier.weight(1f),
          )
        }
        prices.avg1?.let { avg1 ->
          PriceUnit(
            label = stringResource(Res.string.one_day_avg),
            price = { Text(CurrencyFormatter.format(avg1, CurrencyType.EUR)) },
            modifier = Modifier.weight(1f),
          )
        }
        prices.avg7?.let { avg7 ->
          PriceUnit(
            label = stringResource(Res.string.seven_day_avg),
            price = { Text(CurrencyFormatter.format(avg7, CurrencyType.EUR)) },
            modifier = Modifier.weight(1f),
          )
        }
        prices.avg30?.let { avg30 ->
          PriceUnit(
            label = stringResource(Res.string.thirty_day_avg),
            price = { Text(CurrencyFormatter.format(avg30, CurrencyType.EUR)) },
            modifier = Modifier.weight(1f),
          )
        }
      }
    }
  }
}
