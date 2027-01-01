package app.deckbox.network.direct

import assertk.assertThat
import assertk.assertions.isEqualTo
import kotlin.test.Test

class ScrydexCredentialsTest {

  private val credentials = ScrydexCredentials(teamId = "fake-team-id", apiKey = "fake-api-key-4f2a")

  @Test
  fun textFormHidesTheTeamIdAndTheKey() {
    assertThat(credentials.toString()).isEqualTo("ScrydexCredentials(redacted)")
  }

  @Test
  fun textFormStaysHiddenInsideOtherValues() {
    data class Event(val credentials: ScrydexCredentials)

    assertThat("${Event(credentials)} ${listOf(credentials)}")
      .isEqualTo("Event(credentials=ScrydexCredentials(redacted)) [ScrydexCredentials(redacted)]")
  }
}
