package app.deckbox.common.compose

import app.deckbox.core.CurrencyType

expect object CurrencyFormatter {
  fun format(value: Double, type: CurrencyType = CurrencyType.USD): String
}
