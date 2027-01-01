package app.deckbox.ui.pricing

import app.deckbox.common.compose.format.DateLength
import assertk.assertThat
import assertk.assertions.isEqualTo
import kotlin.test.Test
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.UtcOffset
import kotlinx.datetime.asTimeZone

class PriceFormatsTest : FormattingTestCase() {
  private val checkedAt = Instant.parse("2026-12-21T09:30:00Z")

  @Test
  fun aDateInTheCurrentYearHasNoYear() = assertDates(
    now = "2026-12-28T12:00:00Z",
    "en-US" to listOf("Dec 21", "December 21"),
    "en-GB" to listOf("21 Dec", "21 December"),
    "de-DE" to listOf("21. Dez.", "21. Dezember"),
    "ja-JP" to listOf("12月21日", "12月21日"),
  )

  @Test
  fun aDateInAnotherYearHasIt() = assertDates(
    now = "2027-01-02T12:00:00Z",
    "en-US" to listOf("Dec 21, 2026", "December 21, 2026"),
    "en-GB" to listOf("21 Dec 2026", "21 December 2026"),
    "de-DE" to listOf("21.12.2026", "21. Dezember 2026"),
    "ja-JP" to listOf("2026/12/21", "2026年12月21日"),
  )

  /** Late on New Year's Eve in UTC is already the next year in Tokyo. */
  @Test
  fun theDayAndTheYearAreTheDevices() {
    val newYearsEve = Instant.parse("2026-12-31T20:00:00Z")
    val now = Instant.parse("2027-01-01T06:00:00Z")

    assertThat(formats("en-US", now, TimeZone.UTC).date(newYearsEve)).isEqualTo("Dec 31, 2026")
    assertThat(formats("en-US", now, UtcOffset(hours = 9).asTimeZone()).date(newYearsEve)).isEqualTo("Jan 1")
  }

  private fun assertDates(now: String, vararg expected: Pair<String, List<String>>) =
    expected.forEach { (tag, dates) ->
      val formats = formats(tag, Instant.parse(now), TimeZone.UTC)
      assertThat(DateLength.entries.map { formats.date(checkedAt, it) }, tag).isEqualTo(dates)
    }

  private fun formats(tag: String, now: Instant, zone: TimeZone) = PriceFormats(tag, FixedClock(now), zone)
}

internal class FixedClock(private val now: Instant) : Clock {
  override fun now(): Instant = now
}
