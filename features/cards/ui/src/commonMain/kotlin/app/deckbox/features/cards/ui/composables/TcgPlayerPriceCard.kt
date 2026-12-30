package app.deckbox.features.cards.ui.composables

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.deckbox.common.compose.CurrencyFormatter
import app.deckbox.core.extensions.readableFormat
import app.deckbox.core.model.Card
import deckbox.features.cards.ui.generated.resources.Res
import deckbox.features.cards.ui.generated.resources.price_high
import deckbox.features.cards.ui.generated.resources.price_low
import deckbox.features.cards.ui.generated.resources.price_market
import deckbox.features.cards.ui.generated.resources.price_mid
import deckbox.features.cards.ui.generated.resources.tcg_player_first_edition_holofoil
import deckbox.features.cards.ui.generated.resources.tcg_player_first_edition_normal
import deckbox.features.cards.ui.generated.resources.tcg_player_holofoil
import deckbox.features.cards.ui.generated.resources.tcg_player_normal
import deckbox.features.cards.ui.generated.resources.tcg_player_reverse_holofoil
import org.jetbrains.compose.resources.stringResource

@Composable
fun TcgPlayerPriceCard(
  tcgPlayer: Card.TcgPlayer,
  onBuyClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  OutlinedCard(
    modifier = modifier,
  ) {
    PricingHeader(
      title = "TCG Player",
      lastUpdated = "Last updated @ ${tcgPlayer.updatedAt.readableFormat}",
      onBuyClick = onBuyClick,
    )

    tcgPlayer.prices?.let { prices ->
      prices.normal?.let { normal ->
        PriceRow(
          label = stringResource(Res.string.tcg_player_normal),
          price = normal,
        )
      }

      prices.holofoil?.let { holofoil ->
        PriceRow(
          label = stringResource(Res.string.tcg_player_holofoil),
          price = holofoil,
        )
      }

      prices.reverseHolofoil?.let { reverseHolofoil ->
        PriceRow(
          label = stringResource(Res.string.tcg_player_reverse_holofoil),
          price = reverseHolofoil,
        )
      }

      prices.firstEditionNormal?.let { normal ->
        PriceRow(
          label = stringResource(Res.string.tcg_player_first_edition_normal),
          price = normal,
        )
      }

      prices.firstEditionHolofoil?.let { holofoil ->
        PriceRow(
          label = stringResource(Res.string.tcg_player_first_edition_holofoil),
          price = holofoil,
        )
      }
    }
  }
}

@Composable
private fun PriceRow(
  label: String,
  price: Card.TcgPlayer.Price,
  modifier: Modifier = Modifier,
) {
  Column(
    modifier = modifier
      .padding(
        horizontal = 16.dp,
      ),
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.labelLarge,
      color = MaterialTheme.colorScheme.secondary,
    )
    Spacer(Modifier.height(4.dp))
    Row {
      price.market?.let { market ->
        PriceUnit(
          label = stringResource(Res.string.price_market),
          price = { Text(CurrencyFormatter.format(market)) },
          modifier = Modifier.weight(1f),
        )
      }
      price.low?.let { low ->
        PriceUnit(
          label = stringResource(Res.string.price_low),
          price = { Text(CurrencyFormatter.format(low)) },
          modifier = Modifier.weight(1f),
        )
      }
      price.mid?.let { mid ->
        PriceUnit(
          label = stringResource(Res.string.price_mid),
          price = { Text(CurrencyFormatter.format(mid)) },
          modifier = Modifier.weight(1f),
        )
      }
      price.high?.let { high ->
        PriceUnit(
          label = stringResource(Res.string.price_high),
          price = { Text(CurrencyFormatter.format(high)) },
          modifier = Modifier.weight(1f),
        )
      }
    }
    Spacer(Modifier.height(16.dp))
  }
}
