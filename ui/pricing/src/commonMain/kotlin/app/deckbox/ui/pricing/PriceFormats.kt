package app.deckbox.ui.pricing

import androidx.compose.runtime.staticCompositionLocalOf
import app.deckbox.common.compose.format.DateLength
import app.deckbox.common.compose.format.DeviceFormats
import app.deckbox.core.pricing.Money
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.datetime.TimeZone

/** Writes amounts and dates for the composables of this module. Only tests pass anything but the device's own. */
internal class PriceFormats(
  private val languageTag: String? = null,
  clock: Clock = Clock.System,
  timeZone: TimeZone? = null,
) {
  private val deviceFormats = DeviceFormats(languageTag, clock, timeZone)

  fun money(money: Money): String = formatMoney(money, languageTag)

  /** The day of [instant] on this device, without its year when that is the current one. Design 0004, Appendix C. */
  fun date(instant: Instant, length: DateLength = DateLength.Medium): String = deviceFormats.date(instant, length)
}

internal val LocalPriceFormats = staticCompositionLocalOf { PriceFormats() }
