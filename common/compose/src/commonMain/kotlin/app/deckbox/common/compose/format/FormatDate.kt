package app.deckbox.common.compose.format

import kotlinx.datetime.LocalDate

/** How long a date's month is: "21 Dec" or "21 December". */
enum class DateLength { Medium, Long }

/**
 * [date] as the locale writes it, without its year unless [withYear]. Design 0004, Appendix C.
 *
 * @param languageTag a BCP 47 tag such as `de-DE`, or null for the device's formatting locale
 */
internal expect fun formatDate(date: LocalDate, length: DateLength, withYear: Boolean, languageTag: String?): String

/** The Unicode skeleton for a date without its year. */
internal val DateLength.dayAndMonth: String
  get() = when (this) {
    DateLength.Medium -> "MMMd"
    DateLength.Long -> "MMMMd"
  }
