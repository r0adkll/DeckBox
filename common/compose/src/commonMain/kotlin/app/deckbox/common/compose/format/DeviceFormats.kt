package app.deckbox.common.compose.format

import androidx.compose.runtime.staticCompositionLocalOf
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.TimeZoneContext
import kotlinx.datetime.toLocalDateTime

/** Writes dates, times and numbers as the device's locale does. Only tests pass anything but the device's own. */
class DeviceFormats(
  private val languageTag: String? = null,
  private val clock: Clock = Clock.System,
  private val timeZone: TimeZone? = null,
) {
  /** The day of [instant] on this device, without its year when that is the current one. Design 0004, Appendix C. */
  fun date(instant: Instant, length: DateLength = DateLength.Medium): String {
    val date = local(instant).date
    return formatDate(date, length, withYear = date.year != local(clock.now()).year, languageTag)
  }

  /** The hour and minute of [instant] on this device, such as "14:02". */
  fun time(instant: Instant): String = formatTime(local(instant).time, languageTag)

  /** Whether [instant] is on the current day of this device. */
  fun isToday(instant: Instant): Boolean = local(instant).date == local(clock.now()).date

  /** [number] with the locale's grouping, such as "1,240". */
  fun number(number: Int): String = formatNumber(number, languageTag)

  private fun local(instant: Instant): LocalDateTime =
    instant.toLocalDateTime(timeZone ?: TimeZoneContext.System.currentTimeZone())
}

val LocalDeviceFormats = staticCompositionLocalOf { DeviceFormats() }
