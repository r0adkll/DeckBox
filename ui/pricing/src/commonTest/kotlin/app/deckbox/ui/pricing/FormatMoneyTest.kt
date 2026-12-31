package app.deckbox.ui.pricing

import app.deckbox.core.pricing.Money
import assertk.assertThat
import assertk.assertions.isEqualTo
import kotlin.test.Test

/** Pins what each platform prints. Design 0004, Appendix C. */
class FormatMoneyTest : FormattingTestCase() {

  @Test
  fun dollars() = assertFormats(
    Money(91_543, "USD"),
    "en-US" to "$915.43",
    "en-CA" to "US$915.43",
    "de-DE" to "915,43\u00A0$",
    "ja-JP" to "$915.43",
  )

  @Test
  fun yenHasNoDecimals() = assertFormats(
    Money(12_800, "JPY"),
    "en-US" to "¥12,800",
    "en-CA" to "JP¥12,800",
    "de-DE" to "12.800\u00A0¥",
    "ja-JP" to "${japaneseYenSign}12,800",
  )

  @Test
  fun anUnknownCodeComesAfterTheNumber() = assertFormats(
    Money(123_456, "QQQ"),
    "en-US" to "1,234.56\u00A0QQQ",
    "en-CA" to "1,234.56\u00A0QQQ",
    "de-DE" to "1.234,56\u00A0QQQ",
    "ja-JP" to "1,234.56\u00A0QQQ",
  )

  @Test
  fun euros() = assertFormats(
    Money(100, "EUR"),
    "en-US" to "€1.00",
    "de-DE" to "1,00\u00A0€",
  )

  @Test
  fun aCodeThatIsNotACodeIsShownAsDelivered() = assertFormats(Money(100, "usd"), "en-US" to "1.00\u00A0usd")

  /** The platform gives the won no decimals, and `currencyDecimals` gives every code it does not list two. */
  @Test
  fun theDecimalsAreOursAndNotThePlatforms() = assertFormats(Money(123_450, "KRW"), "en-US" to "₩1,234.50")

  @Test
  fun smallAmounts() {
    assertFormats(Money(0, "USD"), "en-US" to "$0.00")
    assertFormats(Money(5, "USD"), "en-US" to "$0.05")
    assertFormats(Money(0, "JPY"), "en-US" to "¥0")
  }

  /** The first integer that a `Double` cannot hold. */
  @Test
  fun aLargeAmountKeepsEveryDigit() {
    assertFormats(Money(9_007_199_254_740_993, "USD"), "en-US" to "$90,071,992,547,409.93")
    assertFormats(Money(9_007_199_254_740_993, "JPY"), "en-US" to "¥9,007,199,254,740,993")
  }

  private fun assertFormats(money: Money, vararg expected: Pair<String, String>) = expected.forEach { (tag, text) ->
    assertThat(formatMoney(money, tag), tag).isEqualTo(text)
  }
}
