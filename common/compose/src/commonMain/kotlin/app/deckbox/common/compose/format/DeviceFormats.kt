package app.deckbox.common.compose.format

import androidx.compose.runtime.staticCompositionLocalOf
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.TimeZoneContext
import kotlinx.datetime.toLocalDateTime

/** Writes dates as the device's locale does. Only tests pass anything but the device's own. */
class DeviceFormats(
  private val languageTag: String? = null,
  private val clock: Clock = Clock.System,
  private val timeZone: TimeZone? = null,
) {
  /** The day of [instant] on this device, without its year when that is the current one. Design 0004, Appendix C. */
  fun date(instant: Instant, length: DateLength = DateLength.Medium): String {
    val zone = timeZone ?: TimeZoneContext.System.currentTimeZone()
    val date = instant.toLocalDateTime(zone).date
    val today = clock.now().toLocalDateTime(zone).date
    return formatDate(date, length, withYear = date.year != today.year, languageTag)
  }
}

val LocalDeviceFormats = staticCompositionLocalOf { DeviceFormats() }
