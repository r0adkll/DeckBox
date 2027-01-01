package app.deckbox.common.compose.format

import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isTrue
import kotlin.test.Test
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.UtcOffset
import kotlinx.datetime.asTimeZone

/** Dates are tested with the prices, in `PriceFormatsTest`. */
class DeviceFormatsTest {

  private val afternoon = Instant.parse("2026-12-28T14:02:00Z")

  @Test
  fun aTimeIsInTheDevicesZoneAndClock() {
    assertThat(formats("en-GB").time(afternoon)).isEqualTo("14:02")
    assertThat(formats("en-GB", UtcOffset(hours = 9).asTimeZone()).time(afternoon)).isEqualTo("23:02")
    // The space before PM is a narrow one on some platforms
    assertThat(formats("en-US").time(afternoon).filterNot { it.isWhitespace() }).isEqualTo("2:02PM")
  }

  @Test
  fun todayIsTheDevicesDay() {
    val evening = Instant.parse("2026-12-28T20:00:00Z")

    assertThat(formats("en-GB").isToday(evening)).isTrue()
    assertThat(formats("en-GB", UtcOffset(hours = 9).asTimeZone()).isToday(evening)).isFalse()
  }

  @Test
  fun numbersAreGrouped() {
    assertThat(formats("en-US").number(1_240)).isEqualTo("1,240")
    assertThat(formats("de-DE").number(1_240)).isEqualTo("1.240")
  }

  private fun formats(tag: String, zone: TimeZone = TimeZone.UTC) = DeviceFormats(tag, Now, zone)

  private object Now : Clock {
    override fun now(): Instant = Instant.parse("2026-12-28T12:00:00Z")
  }
}
