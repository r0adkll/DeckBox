package app.deckbox.decks.impl.validation.rules

import app.deckbox.core.cards.stack
import app.deckbox.decks.impl.energy
import app.deckbox.decks.impl.pokemon
import app.deckbox.decks.impl.trainer
import app.deckbox.features.decks.api.validation.Validation
import assertk.assertThat
import assertk.assertions.isEqualTo
import kotlin.test.Test

class BasicRuleTest {

  private val invalid = Validation.Invalid("basic-rule", "A deck must contain at least one Basic Pokémon card")

  private val charmeleon = pokemon("Charmeleon", subtypes = listOf("Stage 1"), evolvesFrom = "Charmander")

  @Test
  fun `one basic pokemon is enough`() {
    val cards = listOf(charmeleon.stack(4), trainer("Rare Candy").stack(4), pokemon("Charmander").stack(1))

    assertThat(BasicRule.check(cards)).isEqualTo(Validation.Valid)
  }

  @Test
  fun `only evolved pokemon is invalid`() {
    assertThat(BasicRule.check(listOf(charmeleon.stack(4)))).isEqualTo(invalid)
  }

  @Test
  fun `trainers and basic energy do not count as basic pokemon`() {
    val cards = listOf(trainer("Nest Ball").stack(4), energy("Basic Fire Energy").stack(56))

    assertThat(BasicRule.check(cards)).isEqualTo(invalid)
  }

  @Test
  fun `empty deck is invalid`() {
    assertThat(BasicRule.check(emptyList())).isEqualTo(invalid)
  }

  @Test
  fun `evolved pokemon without evolvesFrom counts as basic - documents current behaviour of ignoring subtypes`() {
    val cards = listOf(pokemon("Charmeleon", subtypes = listOf("Stage 1"), evolvesFrom = null).stack())

    assertThat(BasicRule.check(cards)).isEqualTo(Validation.Valid)
  }
}
