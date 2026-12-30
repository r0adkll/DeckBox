package app.deckbox.decks.impl.validation.rules

import app.deckbox.core.model.stack
import app.deckbox.decks.impl.expansion
import app.deckbox.decks.impl.pokemon
import app.deckbox.decks.impl.trainer
import app.deckbox.features.decks.api.validation.Validation
import assertk.assertThat
import assertk.assertions.isEqualTo
import kotlin.test.Test

class PrismStarRuleTest {

  // The apostrophe in this message is typographic, unlike the other rules
  private val invalid = Validation.Invalid(
    rule = "prism-star-rule",
    reason = "You can’t have more than 1 Prism Star card with the same name in your deck",
  )

  @Test
  fun `deck without prism star cards is valid`() {
    assertThat(PrismStarRule.check(listOf(pokemon("Ditto").stack(4)))).isEqualTo(Validation.Valid)
  }

  @Test
  fun `one each of different prism star cards is valid`() {
    val cards = listOf(pokemon("Ditto ◇").stack(1), trainer("Cyrus ◇").stack(1))

    assertThat(PrismStarRule.check(cards)).isEqualTo(Validation.Valid)
  }

  @Test
  fun `two copies of one prism star card is invalid`() {
    assertThat(PrismStarRule.check(listOf(pokemon("Ditto ◇").stack(2)))).isEqualTo(invalid)
  }

  @Test
  fun `same prism star name from two expansions is valid - documents current behaviour of counting per stack`() {
    val first = pokemon("Ditto ◇", expansion("sm8", "LOT"), "154")
    val second = pokemon("Ditto ◇", expansion("promo", "PR"), "1")

    assertThat(PrismStarRule.check(listOf(first.stack(1), second.stack(1)))).isEqualTo(Validation.Valid)
  }
}
