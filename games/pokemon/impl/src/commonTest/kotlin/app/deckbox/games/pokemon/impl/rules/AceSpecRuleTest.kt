package app.deckbox.games.pokemon.impl.rules

import app.deckbox.core.cards.Card
import app.deckbox.core.model.stack
import app.deckbox.games.api.UncheckedReason
import app.deckbox.games.api.Validation
import app.deckbox.games.api.ValidationIssue
import app.deckbox.games.pokemon.impl.CharizardCards
import app.deckbox.games.pokemon.impl.PokemonIssueCodes
import app.deckbox.games.pokemon.impl.deckOf
import app.deckbox.games.pokemon.impl.energy
import app.deckbox.games.pokemon.impl.issues
import app.deckbox.games.pokemon.impl.trainer
import app.deckbox.games.pokemon.impl.unchecked
import assertk.assertThat
import assertk.assertions.isEqualTo
import kotlin.test.Test

class AceSpecRuleTest {

  private val primeCatcher = trainer("Prime Catcher", "sv5-157", subtypes = listOf("Item", "ACE SPEC"))

  @Test
  fun `deck without an ace spec is valid`() {
    assertThat(AceSpecRule.check(deckOf(trainer("Ultra Ball").stack(4)))).isEqualTo(Validation.Valid)
  }

  @Test
  fun `real deck with one ace spec is valid`() {
    assertThat(AceSpecRule.check(deckOf(CharizardCards))).isEqualTo(Validation.Valid)
  }

  @Test
  fun `two copies of one ace spec is invalid`() {
    assertThat(AceSpecRule.check(deckOf(primeCatcher.stack(2)))).isEqualTo(issues(tooMany(2, primeCatcher)))
  }

  @Test
  fun `two different ace specs are invalid even when one is an energy`() {
    val legacyEnergy = energy("Legacy Energy", "sv6-167", subtypes = listOf("Special", "ACE SPEC"))

    assertThat(AceSpecRule.check(deckOf(primeCatcher.stack(1), legacyEnergy.stack(1))))
      .isEqualTo(issues(tooMany(2, primeCatcher, legacyEnergy)))
  }

  @Test
  fun `a card with an unknown subtype is unchecked and not counted`() {
    val unknown = trainer("Master Ball", "sv5-153", subtypes = listOf("Item", null))

    assertThat(AceSpecRule.check(deckOf(primeCatcher.stack(1), unknown.stack(1))))
      .isEqualTo(issues(unchecked(UncheckedReason.Incomplete, unknown)))
  }

  private fun tooMany(actual: Int, vararg cards: Card) = ValidationIssue.GameSpecific(
    code = PokemonIssueCodes.ACE_SPEC_LIMIT,
    args = listOf(actual.toString(), "1"),
    cards = cards.map { it.key },
  )
}
