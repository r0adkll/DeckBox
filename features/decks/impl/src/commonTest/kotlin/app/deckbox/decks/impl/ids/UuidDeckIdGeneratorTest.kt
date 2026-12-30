package app.deckbox.decks.impl.ids

import assertk.assertThat
import assertk.assertions.isNotEqualTo
import assertk.assertions.matches
import kotlin.test.Test

class UuidDeckIdGeneratorTest {

  private val generator = UuidDeckIdGenerator()

  @Test
  fun generate_isLowercaseHyphenatedVersion4Uuid() {
    assertThat(generator.generate())
      .matches(Regex("[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}"))
  }

  @Test
  fun generate_isDifferentEachTime() {
    assertThat(generator.generate()).isNotEqualTo(generator.generate())
  }
}
