package app.deckbox.common.compose.format

import kotlinx.datetime.LocalDate
import platform.Foundation.NSDate
import platform.Foundation.NSDateFormatter
import platform.Foundation.NSDateFormatterLongStyle
import platform.Foundation.NSDateFormatterMediumStyle
import platform.Foundation.NSDateFormatterNoStyle
import platform.Foundation.NSLocale
import platform.Foundation.NSTimeZone
import platform.Foundation.currentLocale
import platform.Foundation.dateWithTimeIntervalSince1970
import platform.Foundation.timeZoneForSecondsFromGMT

internal actual fun formatDate(date: LocalDate, length: DateLength, withYear: Boolean, languageTag: String?): String {
  val formatter = NSDateFormatter()
  formatter.locale = formattingLocale(languageTag)
  formatter.timeZone = NSTimeZone.timeZoneForSecondsFromGMT(0)
  if (withYear) {
    formatter.dateStyle = when (length) {
      DateLength.Medium -> NSDateFormatterMediumStyle
      DateLength.Long -> NSDateFormatterLongStyle
    }
    formatter.timeStyle = NSDateFormatterNoStyle
  } else {
    formatter.setLocalizedDateFormatFromTemplate(length.dayAndMonth)
  }
  return formatter.stringFromDate(NSDate.dateWithTimeIntervalSince1970(date.toEpochDays() * SECONDS_PER_DAY))
}

private const val SECONDS_PER_DAY = 86_400.0

internal fun formattingLocale(languageTag: String?): NSLocale =
  languageTag?.let { NSLocale(localeIdentifier = it) } ?: NSLocale.currentLocale
