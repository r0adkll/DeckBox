package app.deckbox.core.time

import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZoneContext
import kotlinx.datetime.toLocalDateTime

interface FatherTime {

  fun now(): LocalDateTime
  fun nowInEpochMillis(): Long
}

fun FatherTime.nowInstant(): Instant = Instant.fromEpochMilliseconds(nowInEpochMillis())

object GrandFatherTime : FatherTime {

  override fun now(): LocalDateTime {
    return Clock.System.now()
      .toLocalDateTime(TimeZoneContext.System.currentTimeZone())
  }

  override fun nowInEpochMillis(): Long {
    return Clock.System.now().toEpochMilliseconds()
  }
}
