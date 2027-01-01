package app.deckbox.common.compose.format

import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlinx.datetime.LocalDate
import kotlinx.datetime.toJavaLocalDate

internal actual fun formatDate(date: LocalDate, length: DateLength, withYear: Boolean, languageTag: String?): String {
  val formatter = when {
    !withYear -> DateTimeFormatter.ofLocalizedPattern(length.dayAndMonth)
    length == DateLength.Medium -> DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)
    else -> DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG)
  }
  return formatter.localizedBy(formattingLocale(languageTag)).format(date.toJavaLocalDate())
}
