package app.deckbox.network.direct

import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isTrue
import kotlin.test.Test

class CreditsTest {

  @Test
  fun limitIsReachedWhenAllOfItIsSpent() {
    assertThat(DirectUsage(spentToday = 149, limit = 150).isLimitReached).isFalse()
    assertThat(DirectUsage(spentToday = 150, limit = 150).isLimitReached).isTrue()
  }

  @Test
  fun limitLoweredBelowTheCountIsReached() {
    assertThat(DirectUsage(spentToday = 80, limit = 50).isLimitReached).isTrue()
  }

  @Test
  fun limitOfZeroIsReachedAtOnce() {
    assertThat(DirectUsage(spentToday = 0, limit = 0).isLimitReached).isTrue()
  }

  @Test
  fun noLimitIsNeverReached() {
    assertThat(DirectUsage(spentToday = Int.MAX_VALUE, limit = null).isLimitReached).isFalse()
  }

  @Test
  fun planIsPassedOnlyByMoreThanItsTotal() {
    assertThat(CreditUsage(used = 5_000, total = 5_000).isPastPlan).isFalse()
    assertThat(CreditUsage(used = 5_001, total = 5_000).isPastPlan).isTrue()
  }

  @Test
  fun expansionCostsOneCreditForEachPageItFillsOrStarts() {
    val costs = listOf(0, 1, 100, 101, 230).map(CreditCosts::expansionCards)

    assertThat(costs).isEqualTo(listOf(0, 1, 1, 2, 3))
  }
}
