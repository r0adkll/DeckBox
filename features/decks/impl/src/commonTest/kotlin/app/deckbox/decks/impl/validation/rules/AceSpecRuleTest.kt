package app.deckbox.decks.impl.validation.rules

import app.deckbox.core.model.stack
import app.deckbox.decks.impl.CharizardDeck
import app.deckbox.decks.impl.energy
import app.deckbox.decks.impl.trainer
import app.deckbox.features.decks.api.validation.Validation
import assertk.assertThat
import assertk.assertions.isEqualTo
import kotlin.test.Test

class AceSpecRuleTest {

  private val invalid = Validation.Invalid(
    rule = "ace-spec-rule",
    reason = "You can't have more than 1 Ace Spec Trainer in your deck",
  )

  private val primeCatcher = trainer("Prime Catcher", subtypes = listOf("Item", "ACE SPEC"))

  @Test
  fun `deck without an ace spec is valid`() {
    assertThat(AceSpecRule.check(listOf(trainer("Ultra Ball").stack(4)))).isEqualTo(Validation.Valid)
  }

  @Test
  fun `real deck with one ace spec is valid`() {
    assertThat(AceSpecRule.check(CharizardDeck)).isEqualTo(Validation.Valid)
  }

  @Test
  fun `two copies of one ace spec is invalid`() {
    assertThat(AceSpecRule.check(listOf(primeCatcher.stack(2)))).isEqualTo(invalid)
  }

  @Test
  fun `two different ace specs are invalid even when one is an energy`() {
    val legacyEnergy = energy("Legacy Energy", subtypes = listOf("Special", "ACE SPEC"))

    assertThat(AceSpecRule.check(listOf(primeCatcher.stack(1), legacyEnergy.stack(1)))).isEqualTo(invalid)
  }
}
