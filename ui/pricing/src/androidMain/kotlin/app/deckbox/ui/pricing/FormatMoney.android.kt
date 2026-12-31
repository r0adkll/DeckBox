package app.deckbox.ui.pricing

import android.icu.text.NumberFormat
import android.icu.util.Currency
import app.deckbox.core.pricing.Money
import app.deckbox.core.pricing.currencyDecimals
import java.math.BigDecimal
import java.util.Locale

actual fun formatMoney(money: Money, languageTag: String?): String {
  val locale = formattingLocale(languageTag)
  val decimals = currencyDecimals(money.currency)
  // ICU makes a currency of any three letters, so its list decides which ones it knows
  val currency = Currency.getAvailableCurrencies().find { it.currencyCode == money.currency }
  val format = when (currency) {
    null -> NumberFormat.getNumberInstance(locale)
    else -> NumberFormat.getCurrencyInstance(locale)
  }
  // This also sets the currency's own decimals, so it comes first
  if (currency != null) format.currency = currency
  format.minimumFractionDigits = decimals
  format.maximumFractionDigits = decimals
  format.roundingMode = android.icu.math.BigDecimal.ROUND_HALF_EVEN
  val number = format.format(BigDecimal.valueOf(money.minorUnits, decimals))
  return if (currency == null) withUnknownCurrency(number, money.currency) else number
}

internal fun formattingLocale(languageTag: String?): Locale =
  languageTag?.let(Locale::forLanguageTag) ?: Locale.getDefault(Locale.Category.FORMAT)
