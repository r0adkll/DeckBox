package app.deckbox.network.test

import app.deckbox.network.direct.DirectUsage
import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isTrue
import kotlin.test.Test

class FakeDirectModeUsageTest {

  private val usage = FakeDirectModeUsage()

  @Test
  fun startsWithTheDefaultLimitAndNothingSpent() {
    assertThat(usage.observe().value).isEqualTo(DirectUsage(spentToday = 0, limit = 150))
  }

  @Test
  fun raisingOrRemovingTheLimitLiftsIt() {
    usage.spentToday = 150
    assertThat(usage.observe().value.isLimitReached).isTrue()

    usage.dailyCreditLimit = 151
    assertThat(usage.observe().value.isLimitReached).isFalse()

    usage.dailyCreditLimit = 100
    assertThat(usage.observe().value.isLimitReached).isTrue()

    usage.dailyCreditLimit = null
    assertThat(usage.observe().value.isLimitReached).isFalse()
  }

  @Test
  fun resetRestoresTheDefaultLimitAndKeepsTheCount() {
    usage.spentToday = 42
    for (limit in listOf(10, null)) {
      usage.dailyCreditLimit = limit

      usage.reset()

      assertThat(usage.observe().value).isEqualTo(DirectUsage(spentToday = 42, limit = 150))
    }
  }
}
