package app.deckbox.games.pokemon.impl.rules

import app.deckbox.core.model.stack
import app.deckbox.games.api.Validation
import app.deckbox.games.api.ValidationIssue
import app.deckbox.games.pokemon.impl.CharizardCards
import app.deckbox.games.pokemon.impl.deckOf
import app.deckbox.games.pokemon.impl.energy
import app.deckbox.games.pokemon.impl.incomplete
import app.deckbox.games.pokemon.impl.issues
import app.deckbox.games.pokemon.impl.pokemon
import app.deckbox.games.pokemon.impl.unreadable
import assertk.assertThat
import assertk.assertions.isEqualTo
import kotlin.test.Test

class SizeRuleTest {

  @Test
  fun `60 cards across many stacks is valid`() {
    assertThat(SizeRule.check(deckOf(CharizardCards))).isEqualTo(Validation.Valid)
  }

  @Test
  fun `59 cards is invalid`() {
    val deck = deckOf(pokemon("Pikachu").stack(4), energy("Basic Lightning Energy").stack(55))

    assertThat(SizeRule.check(deck)).isEqualTo(wrongSize(59))
  }

  @Test
  fun `61 cards is invalid`() {
    assertThat(SizeRule.check(deckOf(CharizardCards + pokemon("Mew").stack()))).isEqualTo(wrongSize(61))
  }

  @Test
  fun `empty deck is invalid`() {
    assertThat(SizeRule.check(deckOf())).isEqualTo(wrongSize(0))
  }

  @Test
  fun `cards that cannot be checked still count`() {
    val deck = deckOf(
      pokemon("Pikachu").unreadable().stack(4),
      energy("Basic Lightning Energy").incomplete().stack(56),
    )

    assertThat(SizeRule.check(deck)).isEqualTo(Validation.Valid)
  }

  private fun wrongSize(actual: Int) = issues(ValidationIssue.DeckSize(actual = actual, min = 60, max = 60))
}
