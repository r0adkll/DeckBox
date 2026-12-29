package app.deckbox.decks.impl.validation.rules

import app.deckbox.core.model.stack
import app.deckbox.decks.impl.CharizardDeck
import app.deckbox.decks.impl.energy
import app.deckbox.decks.impl.pokemon
import app.deckbox.features.decks.api.validation.Validation
import assertk.assertThat
import assertk.assertions.isEqualTo
import kotlin.test.Test

class SizeRuleTest {

  private val invalid = Validation.Invalid("size-rule", "A deck must contain exactly 60 cards")

  @Test
  fun `60 cards across many stacks is valid`() {
    assertThat(SizeRule.check(CharizardDeck)).isEqualTo(Validation.Valid)
  }

  @Test
  fun `59 cards is invalid`() {
    val cards = listOf(pokemon("Pikachu").stack(4), energy("Basic Lightning Energy").stack(55))

    assertThat(SizeRule.check(cards)).isEqualTo(invalid)
  }

  @Test
  fun `61 cards is invalid`() {
    assertThat(SizeRule.check(CharizardDeck + pokemon("Mew").stack())).isEqualTo(invalid)
  }

  @Test
  fun `empty deck is invalid`() {
    assertThat(SizeRule.check(emptyList())).isEqualTo(invalid)
  }
}
