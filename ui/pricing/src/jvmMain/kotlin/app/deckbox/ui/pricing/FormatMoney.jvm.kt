package app.deckbox.ui.pricing

import app.deckbox.core.pricing.Money
import app.deckbox.core.pricing.currencyDecimals
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.NumberFormat
import java.util.Currency
import java.util.Locale

actual fun formatMoney(money: Money, languageTag: String?): String {
  val locale = formattingLocale(languageTag)
  val decimals = currencyDecimals(money.currency)
  val currency = Currency.getAvailableCurrencies().find { it.currencyCode == money.currency }
  val format = when (currency) {
    null -> NumberFormat.getNumberInstance(locale)
    else -> NumberFormat.getCurrencyInstance(locale)
  }
  if (currency != null) format.currency = currency
  format.minimumFractionDigits = decimals
  format.maximumFractionDigits = decimals
  format.roundingMode = RoundingMode.HALF_EVEN
  val number = format.format(BigDecimal.valueOf(money.minorUnits, decimals))
  return if (currency == null) withUnknownCurrency(number, money.currency) else number
}

internal fun formattingLocale(languageTag: String?): Locale =
  languageTag?.let(Locale::forLanguageTag) ?: Locale.getDefault(Locale.Category.FORMAT)
