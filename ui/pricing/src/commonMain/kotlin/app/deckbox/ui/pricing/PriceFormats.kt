package app.deckbox.ui.pricing

import androidx.compose.runtime.staticCompositionLocalOf
import app.deckbox.core.pricing.Money
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.TimeZoneContext
import kotlinx.datetime.toLocalDateTime

/** Writes amounts and dates for the composables of this module. Only tests pass anything but the device's own. */
internal class PriceFormats(
  private val languageTag: String? = null,
  private val clock: Clock = Clock.System,
  private val timeZone: TimeZone? = null,
) {
  fun money(money: Money): String = formatMoney(money, languageTag)

  /** The day of [instant] on this device, without its year when that is the current one. Design 0004, Appendix C. */
  fun date(instant: Instant, length: DateLength = DateLength.Medium): String {
    val zone = timeZone ?: TimeZoneContext.System.currentTimeZone()
    val date = instant.toLocalDateTime(zone).date
    val today = clock.now().toLocalDateTime(zone).date
    return formatDate(date, length, withYear = date.year != today.year, languageTag)
  }
}

internal val LocalPriceFormats = staticCompositionLocalOf { PriceFormats() }
