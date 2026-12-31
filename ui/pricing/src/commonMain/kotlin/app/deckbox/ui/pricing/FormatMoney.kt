package app.deckbox.ui.pricing

import app.deckbox.core.pricing.Money

/**
 * [money] in full, with exactly the decimals [currencyDecimals][app.deckbox.core.pricing.currencyDecimals] gives its
 * currency. Never rounded or shortened. Design 0004, section 6 and Appendix C.
 *
 * The locale decides the grouping, the decimal mark and the symbol. A currency code that the platform does not know
 * comes after the number, as delivered.
 *
 * @param languageTag a BCP 47 tag such as `de-DE`, or null for the device's formatting locale
 */
expect fun formatMoney(money: Money, languageTag: String? = null): String

/** The space does not break, so the code stays on the number's line. */
internal fun withUnknownCurrency(number: String, code: String): String = "$number\u00A0$code"
