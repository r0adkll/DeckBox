package app.deckbox.core.pricing

import kotlin.math.abs
import kotlin.math.floor

/**
 * An amount in one currency, held as an integer so that sums do not drift. Design 0004, section 6.
 *
 * @property minorUnits cents for USD, whole yen for JPY; see [currencyDecimals]
 * @property currency ISO 4217 code, as delivered
 */
data class Money(val minorUnits: Long, val currency: String)

/** How many decimals the currency [code] has. A code the table does not know has 2. Design 0004, section 6. */
fun currencyDecimals(code: String): Int = when (code) {
  "JPY" -> 0
  else -> 2
}

/**
 * Converts a delivered price to minor units, rounding half up. Design 0004, section 6.
 *
 * A value within one part in 10^12 below a half rounds up too, because the nearest [Double] to a price such as 1.005
 * is slightly less than it. From 5 * 10^11 minor units that tolerance is half a unit or more, so whole amounts of
 * that size come out one unit too high.
 *
 * @throws IllegalArgumentException if [value] is not finite, or [decimals] is negative
 */
fun toMinorUnits(value: Double, decimals: Int): Long {
  require(value.isFinite()) { "Not an amount: $value" }
  require(decimals >= 0) { "Negative decimals: $decimals" }
  var scaled = value
  repeat(decimals) { scaled *= 10 }
  val whole = floor(scaled)
  // Compared, not added to the value, which would lose the tolerance's own digits on large amounts.
  val roundsUp = scaled - whole >= 0.5 - abs(scaled) * ROUNDING_TOLERANCE
  return whole.toLong() + if (roundsUp) 1 else 0
}

private const val ROUNDING_TOLERANCE = 1e-12
