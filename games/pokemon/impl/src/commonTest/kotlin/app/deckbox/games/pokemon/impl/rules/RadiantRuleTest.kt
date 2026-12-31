package app.deckbox.games.pokemon.impl.rules

import app.deckbox.core.cards.Card
import app.deckbox.core.cards.stack
import app.deckbox.games.api.UncheckedReason
import app.deckbox.games.api.Validation
import app.deckbox.games.api.ValidationIssue
import app.deckbox.games.pokemon.impl.CharizardCards
import app.deckbox.games.pokemon.impl.PokemonIssueCodes
import app.deckbox.games.pokemon.impl.deckOf
import app.deckbox.games.pokemon.impl.incomplete
import app.deckbox.games.pokemon.impl.issues
import app.deckbox.games.pokemon.impl.pokemon
import app.deckbox.games.pokemon.impl.unchecked
import assertk.assertThat
import assertk.assertions.isEqualTo
import kotlin.test.Test

class RadiantRuleTest {

  private val radiantCharizard = pokemon("Radiant Charizard", "swsh12pt5-20", listOf("Basic", "Radiant"))
  private val radiantGreninja = pokemon("Radiant Greninja", "swsh10-46", listOf("Basic", "Radiant"))

  @Test
  fun `deck without a radiant pokemon is valid`() {
    assertThat(RadiantRule.check(deckOf(pokemon("Pikachu").stack(4)))).isEqualTo(Validation.Valid)
  }

  @Test
  fun `real deck with one radiant pokemon is valid`() {
    assertThat(RadiantRule.check(deckOf(CharizardCards))).isEqualTo(Validation.Valid)
  }

  @Test
  fun `two copies of one radiant pokemon is invalid`() {
    assertThat(RadiantRule.check(deckOf(radiantCharizard.stack(2)))).isEqualTo(issues(tooMany(2, radiantCharizard)))
  }

  @Test
  fun `two different radiant pokemon are invalid`() {
    assertThat(RadiantRule.check(deckOf(radiantCharizard.stack(1), radiantGreninja.stack(1))))
      .isEqualTo(issues(tooMany(2, radiantCharizard, radiantGreninja)))
  }

  @Test
  fun `an incomplete radiant is unchecked and not counted`() {
    val incomplete = radiantGreninja.incomplete()

    assertThat(RadiantRule.check(deckOf(radiantCharizard.stack(1), incomplete.stack(1))))
      .isEqualTo(issues(unchecked(UncheckedReason.Incomplete, incomplete)))
  }

  private fun tooMany(actual: Int, vararg cards: Card) = ValidationIssue.GameSpecific(
    code = PokemonIssueCodes.RADIANT_LIMIT,
    args = listOf(actual.toString(), "1"),
    cards = cards.map { it.key },
  )
}
