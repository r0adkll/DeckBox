package app.deckbox.common.compose.format

import kotlinx.datetime.LocalTime

internal expect fun formatTime(time: LocalTime, languageTag: String?): String

internal expect fun formatNumber(number: Int, languageTag: String?): String
