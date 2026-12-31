package app.deckbox.ui.pricing

import app.deckbox.core.pricing.Money
import app.deckbox.core.pricing.currencyDecimals
import kotlin.math.absoluteValue
import platform.Foundation.ISOCurrencyCodes
import platform.Foundation.NSDecimalNumber
import platform.Foundation.NSLocale
import platform.Foundation.NSNumberFormatter
import platform.Foundation.NSNumberFormatterCurrencyStyle
import platform.Foundation.NSNumberFormatterDecimalStyle
import platform.Foundation.NSNumberFormatterRoundHalfEven
import platform.Foundation.currentLocale

actual fun formatMoney(money: Money, languageTag: String?): String {
  val decimals = currencyDecimals(money.currency)
  val isKnown = money.currency in NSLocale.ISOCurrencyCodes
  val formatter = NSNumberFormatter()
  formatter.locale = formattingLocale(languageTag)
  formatter.numberStyle = if (isKnown) NSNumberFormatterCurrencyStyle else NSNumberFormatterDecimalStyle
  // This also sets the currency's own decimals, so it comes first
  if (isKnown) formatter.currencyCode = money.currency
  formatter.minimumFractionDigits = decimals.toULong()
  formatter.maximumFractionDigits = decimals.toULong()
  formatter.roundingMode = NSNumberFormatterRoundHalfEven
  val amount = NSDecimalNumber.decimalNumberWithMantissa(
    mantissa = money.minorUnits.absoluteValue.toULong(),
    exponent = (-decimals).toShort(),
    isNegative = money.minorUnits < 0,
  )
  val number = checkNotNull(formatter.stringFromNumber(amount)) { "Not formatted: $money" }
  return if (isKnown) number else withUnknownCurrency(number, money.currency)
}

internal fun formattingLocale(languageTag: String?): NSLocale =
  languageTag?.let { NSLocale(localeIdentifier = it) } ?: NSLocale.currentLocale
