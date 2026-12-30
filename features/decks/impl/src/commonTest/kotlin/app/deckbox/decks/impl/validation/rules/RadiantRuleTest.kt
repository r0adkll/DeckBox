package app.deckbox.decks.impl.validation.rules

import app.deckbox.core.model.stack
import app.deckbox.decks.impl.CharizardDeck
import app.deckbox.decks.impl.pokemon
import app.deckbox.features.decks.api.validation.Validation
import assertk.assertThat
import assertk.assertions.isEqualTo
import kotlin.test.Test

class RadiantRuleTest {

  private val invalid = Validation.Invalid(
    rule = "radiant-rule",
    reason = "You can't have more than 1 Radiant Pokémon in your deck",
  )

  private val radiantCharizard = pokemon("Radiant Charizard", subtypes = listOf("Basic", "Radiant"))
  private val radiantGreninja = pokemon("Radiant Greninja", subtypes = listOf("Basic", "Radiant"))

  @Test
  fun `deck without a radiant pokemon is valid`() {
    assertThat(RadiantRule.check(listOf(pokemon("Pikachu").stack(4)))).isEqualTo(Validation.Valid)
  }

  @Test
  fun `real deck with one radiant pokemon is valid`() {
    assertThat(RadiantRule.check(CharizardDeck)).isEqualTo(Validation.Valid)
  }

  @Test
  fun `two copies of one radiant pokemon is invalid`() {
    assertThat(RadiantRule.check(listOf(radiantCharizard.stack(2)))).isEqualTo(invalid)
  }

  @Test
  fun `two different radiant pokemon are invalid`() {
    assertThat(RadiantRule.check(listOf(radiantCharizard.stack(1), radiantGreninja.stack(1)))).isEqualTo(invalid)
  }
}
