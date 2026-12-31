package app.deckbox.ui.pricing

import androidx.compose.ui.input.key.Key
import kotlin.test.Test

/** Draws every state, to compare with `docs/design/assets/0004/price-card-states.svg` and `card-detail-phone.svg`. */
class PriceCardRenderTest {

  @Test
  fun everyState() = PriceCardStates.forEach { (name, state) ->
    render("price-card-$name") { Events().PriceCard(state) }
  }

  @Test
  fun keyboardFocus() {
    val state = loaded(StalePrices, ThreeVariants, refresh = RefreshOffer.Offered(1))
    listOf("chip" to 2, "button" to 4).forEach { (control, tabs) ->
      render("price-card-focused-$control", prepare = { repeat(tabs) { press(Key.Tab) } }) { Events().PriceCard(state) }
    }
  }

  @Test
  fun wideAmounts() {
    render("price-card-a-wide", "en-CA") { Events().PriceCard(loaded()) }
    render("price-card-a-widest", "en-CA") { Events().PriceCard(loaded(HighPrices)) }
  }
}
