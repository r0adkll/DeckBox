package app.deckbox.core.pricing

import assertk.assertFailure
import assertk.assertThat
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isInstanceOf
import kotlin.test.Test

class MoneyTest {

  @Test
  fun `decimals per currency`() {
    val decimals = listOf("USD", "JPY", "EUR", "GBP", "").associateWith(::currencyDecimals)
    assertThat(decimals).isEqualTo(mapOf("USD" to 2, "JPY" to 0, "EUR" to 2, "GBP" to 2, "" to 2))
  }

  @Test
  fun `a price is rounded half up to minor units`() {
    val cases = listOf(
      Triple(0.0, 2, 0L),
      Triple(0.285, 2, 29L),
      Triple(1.005, 2, 101L),
      Triple(0.005, 2, 1L),
      Triple(1234.5, 2, 123_450L),
      Triple(0.0049, 2, 0L),
      Triple(0.125, 2, 13L),
      Triple(915.43, 2, 91_543L),
      Triple(12_800.0, 0, 12_800L),
      Triple(1234.5, 0, 1_235L),
      Triple(1234.4, 0, 1_234L),
    )
    for ((value, decimals, expected) in cases) {
      assertThat(toMinorUnits(value, decimals), "$value with $decimals decimals").isEqualTo(expected)
    }
  }

  @Test
  fun `the tolerance does not round up a value that is really below a half`() {
    assertThat(toMinorUnits(1.00499999, 2)).isEqualTo(100L)
    assertThat(toMinorUnits(1.0049999999, 2)).isEqualTo(100L)
    assertThat(toMinorUnits(99_999.499999, 0)).isEqualTo(99_999L)
  }

  @Test
  fun `every cent value to a million survives the round trip`() {
    val wrong = (0L..1_000_000L).filter { toMinorUnits(it / 100.0, 2) != it }
    assertThat(wrong).isEmpty()
  }

  @Test
  fun `every half cent to ten thousand dollars rounds up`() {
    val wrong = (0L until 1_000_000L).filter { cents -> toMinorUnits((cents * 10 + 5) / 1000.0, 2) != cents + 1 }
    assertThat(wrong).isEmpty()
  }

  @Test
  fun `large amounts are exact below the size where the tolerance reaches half a unit`() {
    assertThat(toMinorUnits(1_234_567_890.12, 2)).isEqualTo(123_456_789_012L)
    assertThat(toMinorUnits(400_000_000_000.0, 0)).isEqualTo(400_000_000_000L)
    assertThat(toMinorUnits(4_999_999_999.99, 2)).isEqualTo(499_999_999_999L)
  }

  @Test
  fun `a value that is not a number is rejected rather than counted as zero`() {
    for (value in listOf(Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY)) {
      assertFailure { toMinorUnits(value, 2) }.isInstanceOf<IllegalArgumentException>()
    }
  }
}
