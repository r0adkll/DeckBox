package app.deckbox.common.compose.extensions

import androidx.compose.runtime.Composable
import deckbox.common.compose.generated.resources.Res
import deckbox.common.compose.generated.resources.time_ago_days
import deckbox.common.compose.generated.resources.time_ago_hours
import deckbox.common.compose.generated.resources.time_ago_minutes
import deckbox.common.compose.generated.resources.time_ago_months
import deckbox.common.compose.generated.resources.time_ago_now
import deckbox.common.compose.generated.resources.time_ago_years
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.TimeZoneContext
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import org.jetbrains.compose.resources.stringResource

val LocalDateTime.timeAgo: String
  @Composable get() {
    val now = Clock.System.now().toLocalDateTime(TimeZoneContext.System.currentTimeZone())
    val nowMs = now.toInstant(TimeZone.UTC).toEpochMilliseconds()
    val thisMs = toInstant(TimeZone.UTC).toEpochMilliseconds()
    return timeAgo((nowMs - thisMs).milliseconds)
  }

val Instant.timeAgo: String
  @Composable get() = timeAgo(Clock.System.now() - this)

@Composable
private fun timeAgo(elapsedDuration: Duration): String {
  return when {
    elapsedDuration < 5.minutes -> stringResource(Res.string.time_ago_now)
    elapsedDuration < 1.hours -> stringResource(
      Res.string.time_ago_minutes,
      (elapsedDuration.inWholeMinutes % 60).toInt(),
    )
    elapsedDuration < 1.days -> stringResource(Res.string.time_ago_hours, (elapsedDuration.inWholeHours % 24).toInt())
    elapsedDuration < 30.days -> stringResource(Res.string.time_ago_days, elapsedDuration.inWholeDays.toInt())
    elapsedDuration < 365.days -> stringResource(
      Res.string.time_ago_months,
      (elapsedDuration.inWholeDays / 30).toInt(),
    )
    else -> stringResource(Res.string.time_ago_years, (elapsedDuration.inWholeDays / 365).toInt())
  }
}
