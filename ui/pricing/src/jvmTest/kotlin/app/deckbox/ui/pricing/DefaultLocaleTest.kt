package app.deckbox.ui.pricing

import app.deckbox.core.pricing.Money
import assertk.assertThat
import assertk.assertions.isEqualTo
import java.util.Locale
import kotlin.test.AfterTest
import kotlin.test.Test

class DefaultLocaleTest : FormattingTestCase() {
  private val display = Locale.getDefault(Locale.Category.DISPLAY)
  private val format = Locale.getDefault(Locale.Category.FORMAT)

  @AfterTest
  fun restore() {
    Locale.setDefault(Locale.Category.DISPLAY, display)
    Locale.setDefault(Locale.Category.FORMAT, format)
  }

  @Test
  fun withNoTagTheFormattingLocaleDecides() {
    Locale.setDefault(Locale.Category.DISPLAY, Locale.US)
    Locale.setDefault(Locale.Category.FORMAT, Locale.GERMANY)

    assertThat(formatMoney(Money(91_543, "USD"))).isEqualTo("915,43\u00A0$")
  }
}
