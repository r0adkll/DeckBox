package app.deckbox.network.direct

import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isNull
import kotlin.test.Test
import kotlinx.coroutines.test.runTest

class NoDirectModeTest {

  @Test
  fun credentialsAreNeverKept() = runTest {
    val saved = NoScrydexCredentials.save(ScrydexCredentials(teamId = "fake-team-id", apiKey = "fake-api-key"))

    assertThat(saved).isEqualTo(ScrydexKeyState.NoKey)
    assertThat(NoScrydexCredentials.credentials()).isNull()
    assertThat(NoScrydexCredentials.check()).isEqualTo(ScrydexKeyState.NoKey)
    assertThat(NoScrydexCredentials.retryRead()).isEqualTo(ScrydexKeyState.NoKey)
    assertThat(NoScrydexCredentials.observe().value).isEqualTo(ScrydexKeyState.NoKey)

    NoScrydexCredentials.remove()
    assertThat(NoScrydexCredentials.observe().value).isEqualTo(ScrydexKeyState.NoKey)
  }

  @Test
  fun usageHasNoLimitAndTakesNone() {
    NoDirectModeUsage.dailyCreditLimit = 0

    assertThat(NoDirectModeUsage.dailyCreditLimit).isNull()
    assertThat(NoDirectModeUsage.observe().value).isEqualTo(DirectUsage(spentToday = 0, limit = null))
    assertThat(NoDirectModeUsage.observe().value.isLimitReached).isFalse()

    NoDirectModeUsage.reset()
    assertThat(NoDirectModeUsage.dailyCreditLimit).isNull()
  }
}
