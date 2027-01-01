package app.deckbox.common.compose.format

import kotlinx.datetime.LocalTime
import platform.Foundation.NSDate
import platform.Foundation.NSDateFormatter
import platform.Foundation.NSDateFormatterNoStyle
import platform.Foundation.NSDateFormatterShortStyle
import platform.Foundation.NSNumber
import platform.Foundation.NSNumberFormatter
import platform.Foundation.NSNumberFormatterDecimalStyle
import platform.Foundation.NSTimeZone
import platform.Foundation.dateWithTimeIntervalSince1970
import platform.Foundation.timeZoneForSecondsFromGMT

internal actual fun formatTime(time: LocalTime, languageTag: String?): String {
  val formatter = NSDateFormatter()
  formatter.locale = formattingLocale(languageTag)
  formatter.timeZone = NSTimeZone.timeZoneForSecondsFromGMT(0)
  formatter.dateStyle = NSDateFormatterNoStyle
  formatter.timeStyle = NSDateFormatterShortStyle
  return formatter.stringFromDate(NSDate.dateWithTimeIntervalSince1970(time.toSecondOfDay().toDouble()))
}

internal actual fun formatNumber(number: Int, languageTag: String?): String {
  val formatter = NSNumberFormatter()
  formatter.locale = formattingLocale(languageTag)
  formatter.numberStyle = NSNumberFormatterDecimalStyle
  return checkNotNull(formatter.stringFromNumber(NSNumber(int = number))) { "Not formatted: $number" }
}
