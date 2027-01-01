package app.deckbox.common.compose.format

import android.icu.text.DateFormat
import android.icu.util.TimeZone
import java.util.Date
import kotlinx.datetime.LocalDate

internal actual fun formatDate(date: LocalDate, length: DateLength, withYear: Boolean, languageTag: String?): String {
  val locale = formattingLocale(languageTag)
  val format = when {
    !withYear -> DateFormat.getPatternInstance(length.dayAndMonth, locale)
    length == DateLength.Medium -> DateFormat.getDateInstance(DateFormat.MEDIUM, locale)
    else -> DateFormat.getDateInstance(DateFormat.LONG, locale)
  }
  format.timeZone = TimeZone.GMT_ZONE
  return format.format(Date(date.toEpochDays() * MILLIS_PER_DAY))
}

private const val MILLIS_PER_DAY = 86_400_000L
