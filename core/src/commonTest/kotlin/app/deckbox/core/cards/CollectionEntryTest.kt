package app.deckbox.core.cards

import assertk.assertFailure
import assertk.assertThat
import assertk.assertions.hasSize
import assertk.assertions.isEqualTo
import assertk.assertions.isInstanceOf
import kotlin.test.Test

class CollectionEntryTest {

  private val unrefined = CollectionEntry.Identity(CardKey("pokemon:en:base1-4"), "holofoil")

  @Test
  fun `unrefined entries of the same card and variant have one identity`() {
    assertThat(CollectionEntry.Identity(CardKey("pokemon:en:base1-4"), "holofoil")).isEqualTo(unrefined)
  }

  @Test
  fun `every part of the identity separates entries`() {
    val identities = setOf(
      unrefined,
      unrefined.copy(cardKey = CardKey("pokemon:ja:base1-4")),
      unrefined.copy(variant = "normal"),
      unrefined.copy(condition = "NM"),
      unrefined.copy(condition = "LP"),
      unrefined.copy(gradeCompany = "PSA", grade = "10"),
      unrefined.copy(gradeCompany = "PSA", grade = "9"),
      unrefined.copy(gradeCompany = "CGC", grade = "10"),
    )
    assertThat(identities).hasSize(8)
  }

  @Test
  fun `a grade and a grading company are set together`() {
    assertFailure { unrefined.copy(grade = "10") }.isInstanceOf<IllegalArgumentException>()
    assertFailure { unrefined.copy(gradeCompany = "PSA") }.isInstanceOf<IllegalArgumentException>()
  }

  @Test
  fun `a graded entry has no condition`() {
    assertFailure { unrefined.copy(condition = "NM", gradeCompany = "PSA", grade = "10") }
      .isInstanceOf<IllegalArgumentException>()
  }
}
