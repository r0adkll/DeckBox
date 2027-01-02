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
  fun theHintIsTheEndOfTheKeyAndNeverMostOfIt() {
    val hints = listOf("fake-api-key-4f2a", "fake-key4f2a", "fakekey4f2a", "4f2a", "4f", "")
      .map { ScrydexCredentials(teamId = "fake-team-id", apiKey = it).keyHint }

    assertThat(hints).isEqualTo(listOf("4f2a", "4f2a", "", "", "", ""))
  }

  @Test
  fun textFormStaysHiddenInsideOtherValues() {
    data class Event(val credentials: ScrydexCredentials)

    assertThat("${Event(credentials)} ${listOf(credentials)}")
      .isEqualTo("Event(credentials=ScrydexCredentials(redacted)) [ScrydexCredentials(redacted)]")
  }
}
