package app.deckbox.common.test.time

import app.deckbox.core.time.FatherTime
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant

/**
 * A [FatherTime] that stands still at [now] until a test moves it.
 */
class FakeFatherTime(
  var now: LocalDateTime = LocalDateTime(2024, 1, 1, 0, 0),
) : FatherTime {

  override fun now(): LocalDateTime = now

  override fun nowInEpochMillis(): Long = now.toInstant(TimeZone.UTC).toEpochMilliseconds()
}
