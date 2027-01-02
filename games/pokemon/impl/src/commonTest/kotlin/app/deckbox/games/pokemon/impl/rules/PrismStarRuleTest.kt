package app.deckbox.games.pokemon.impl.rules

import app.deckbox.core.cards.Card
import app.deckbox.core.cards.stack
import app.deckbox.games.api.UncheckedReason
import app.deckbox.games.api.Validation
import app.deckbox.games.api.ValidationIssue
import app.deckbox.games.pokemon.impl.deckOf
import app.deckbox.games.pokemon.impl.issues
import app.deckbox.games.pokemon.impl.japanesePokemon
import app.deckbox.games.pokemon.impl.pokemon
import app.deckbox.games.pokemon.impl.trainer
import app.deckbox.games.pokemon.impl.unchecked
import assertk.assertThat
import assertk.assertions.isEqualTo
import kotlin.test.Test

class PrismStarRuleTest {

  private val ditto = pokemon("Ditto ◇", "sm8-154")

  @Test
  fun `deck without prism star cards is valid`() {
    assertThat(PrismStarRule.check(deckOf(pokemon("Ditto").stack(4)))).isEqualTo(Validation.Valid)
  }

  @Test
  fun `one each of different prism star cards is valid`() {
    assertThat(PrismStarRule.check(deckOf(ditto.stack(1), trainer("Cyrus ◇").stack(1)))).isEqualTo(Validation.Valid)
  }

  @Test
  fun `two copies of one prism star card is invalid`() {
    assertThat(PrismStarRule.check(deckOf(ditto.stack(2)))).isEqualTo(tooMany("Ditto ◇", 2, ditto))
  }

  @Test
  fun `same prism star name from two expansions is invalid`() {
    val promo = pokemon("Ditto ◇", "smp-1")

    assertThat(PrismStarRule.check(deckOf(ditto.stack(1), promo.stack(1))))
      .isEqualTo(tooMany("Ditto ◇", 2, ditto, promo))
  }

  @Test
  fun `prism star names that differ only in case are one name`() {
    val first = pokemon("Ho-Oh ◇", "sm8-1")
    val second = pokemon("Ho-oh ◇", "smp-2")

    assertThat(PrismStarRule.check(deckOf(first.stack(1), second.stack(1))))
      .isEqualTo(tooMany("Ho-Oh ◇", 2, first, second))
  }

  @Test
  fun `a japanese prism star counts with its english print`() {
    val japanese = japanesePokemon("メタモン◇", nameEn = "Ditto ◇", id = "sm8_ja-1")

    assertThat(PrismStarRule.check(deckOf(ditto.stack(1), japanese.stack(1))))
      .isEqualTo(tooMany("Ditto ◇", 2, ditto, japanese))
  }

  @Test
  fun `a prism star marked by subtype only is limited`() {
    val marked = pokemon("Ditto", "sm8-154", subtypes = listOf("Basic", "Prism Star"))

    assertThat(PrismStarRule.check(deckOf(marked.stack(2)))).isEqualTo(tooMany("Ditto", 2, marked))
  }

  @Test
  fun `a prism star with no english name is unchecked`() {
    val japanese = japanesePokemon("メタモン◇", nameEn = null)

    assertThat(PrismStarRule.check(deckOf(japanese.stack(2))))
      .isEqualTo(issues(unchecked(UncheckedReason.NoEnglishName, japanese)))
  }

  private fun tooMany(name: String, actual: Int, vararg cards: Card) =
    issues(ValidationIssue.CopyLimit(name, actual, limit = 1, cards = cards.map { it.key }))
}
