package app.deckbox.games.pokemon.impl.rules

import app.deckbox.core.cards.stack
import app.deckbox.games.api.UncheckedReason
import app.deckbox.games.api.Validation
import app.deckbox.games.api.ValidationIssue
import app.deckbox.games.pokemon.impl.PokemonIssueCodes
import app.deckbox.games.pokemon.impl.deckOf
import app.deckbox.games.pokemon.impl.energy
import app.deckbox.games.pokemon.impl.incomplete
import app.deckbox.games.pokemon.impl.issues
import app.deckbox.games.pokemon.impl.japanesePokemon
import app.deckbox.games.pokemon.impl.pokemon
import app.deckbox.games.pokemon.impl.trainer
import app.deckbox.games.pokemon.impl.unchecked
import assertk.assertThat
import assertk.assertions.isEqualTo
import kotlin.test.Test

class BasicRuleTest {

  private val noBasic = issues(
    ValidationIssue.GameSpecific(PokemonIssueCodes.NO_BASIC_POKEMON, args = emptyList(), cards = emptyList()),
  )

  private val charmeleon = pokemon("Charmeleon", subtypes = listOf("Stage 1"), evolvesFrom = "Charmander")

  @Test
  fun `one basic pokemon is enough`() {
    val deck = deckOf(charmeleon.stack(4), trainer("Rare Candy").stack(4), pokemon("Charmander").stack(1))

    assertThat(BasicRule.check(deck)).isEqualTo(Validation.Valid)
  }

  @Test
  fun `only evolved pokemon is invalid`() {
    assertThat(BasicRule.check(deckOf(charmeleon.stack(4)))).isEqualTo(noBasic)
  }

  @Test
  fun `trainers and basic energy do not count as basic pokemon`() {
    val deck = deckOf(trainer("Nest Ball").stack(4), energy("Basic Fire Energy").stack(56))

    assertThat(BasicRule.check(deck)).isEqualTo(noBasic)
  }

  @Test
  fun `empty deck is invalid`() {
    assertThat(BasicRule.check(deckOf())).isEqualTo(noBasic)
  }

  @Test
  fun `evolved pokemon without evolvesFrom is not basic`() {
    val deck = deckOf(pokemon("Charmeleon", subtypes = listOf("Stage 1"), evolvesFrom = null).stack())

    assertThat(BasicRule.check(deck)).isEqualTo(noBasic)
  }

  @Test
  fun `a deck whose only basics are babies is valid`() {
    val pichu = pokemon("Pichu", subtypes = listOf("Baby"))
    val cleffa = pokemon("Cleffa", "neo1-20", subtypes = listOf("Baby"))

    assertThat(BasicRule.check(deckOf(charmeleon.stack(4), pichu.stack(4), cleffa.stack(4))))
      .isEqualTo(Validation.Valid)
  }

  @Test
  fun `without a known basic a pokemon with no subtypes leaves the rule unchecked`() {
    val unmarked = pokemon("Mew", subtypes = emptyList())

    assertThat(BasicRule.check(deckOf(charmeleon.stack(), unmarked.stack())))
      .isEqualTo(issues(unchecked(UncheckedReason.Incomplete, unmarked)))
  }

  @Test
  fun `pokemon with no subtypes and incomplete cards are reported together`() {
    val incomplete = pokemon("Mew", id = "sv1-2").incomplete()
    val unmarked = pokemon("Pikachu", id = "sv1-3", subtypes = emptyList())

    assertThat(BasicRule.check(deckOf(unmarked.stack(), incomplete.stack())))
      .isEqualTo(issues(unchecked(UncheckedReason.Incomplete, incomplete, unmarked)))
  }

  @Test
  fun `a known basic is enough beside a pokemon with no subtypes`() {
    val deck = deckOf(pokemon("Charmander").stack(), pokemon("Mew", "sv1-2", subtypes = emptyList()).stack())

    assertThat(BasicRule.check(deck)).isEqualTo(Validation.Valid)
  }

  @Test
  fun `a trainer with no subtypes is not a pokemon that could be the basic`() {
    assertThat(BasicRule.check(deckOf(trainer("Potion", subtypes = emptyList()).stack()))).isEqualTo(noBasic)
  }

  @Test
  fun `japanese basic pokemon counts by its canonical subtype`() {
    assertThat(BasicRule.check(deckOf(japanesePokemon("ピカチュウ", nameEn = "Pikachu").stack())))
      .isEqualTo(Validation.Valid)
  }

  @Test
  fun `without a known basic an incomplete card leaves the rule unchecked`() {
    val incomplete = pokemon("Mew", id = "sv1-2").incomplete()

    assertThat(BasicRule.check(deckOf(charmeleon.stack(), incomplete.stack())))
      .isEqualTo(issues(unchecked(UncheckedReason.Incomplete, incomplete)))
  }

  @Test
  fun `a known basic is enough beside an incomplete card`() {
    val deck = deckOf(pokemon("Charmander").stack(), pokemon("Mew", id = "sv1-2").incomplete().stack())

    assertThat(BasicRule.check(deck)).isEqualTo(Validation.Valid)
  }

  @Test
  fun `a null among the subtypes leaves the rule unchecked`() {
    val unknown = pokemon("Mew", subtypes = listOf("ex", null))

    assertThat(BasicRule.check(deckOf(unknown.stack())))
      .isEqualTo(issues(unchecked(UncheckedReason.Incomplete, unknown)))
  }
}
