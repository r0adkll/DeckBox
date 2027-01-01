package app.deckbox.common.compose.format

import java.text.NumberFormat
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlinx.datetime.LocalTime
import kotlinx.datetime.toJavaLocalTime

internal actual fun formatTime(time: LocalTime, languageTag: String?): String =
  DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)
    .withLocale(formattingLocale(languageTag))
    .format(time.toJavaLocalTime())

internal actual fun formatNumber(number: Int, languageTag: String?): String =
  NumberFormat.getIntegerInstance(formattingLocale(languageTag)).format(number)
