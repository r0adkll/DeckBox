package app.deckbox.decks.impl.validation.rules

import app.deckbox.core.cards.stack
import app.deckbox.decks.impl.CharizardDeck
import app.deckbox.decks.impl.ObsidianFlames
import app.deckbox.decks.impl.Pokemon151
import app.deckbox.decks.impl.energy
import app.deckbox.decks.impl.pokemon
import app.deckbox.decks.impl.trainer
import app.deckbox.features.decks.api.validation.Validation
import assertk.assertThat
import assertk.assertions.isEqualTo
import kotlin.test.Test

class DuplicateRuleTest {

  private val invalid = Validation.Invalid("duplicate-rule", "You can only have 4 cards of the same name")

  @Test
  fun `real deck with four copies and six basic energy is valid`() {
    assertThat(DuplicateRule.check(CharizardDeck)).isEqualTo(Validation.Valid)
  }

  @Test
  fun `empty deck is valid`() {
    assertThat(DuplicateRule.check(emptyList())).isEqualTo(Validation.Valid)
  }

  @Test
  fun `five copies of one card is invalid`() {
    assertThat(DuplicateRule.check(listOf(trainer("Ultra Ball").stack(5)))).isEqualTo(invalid)
  }

  @Test
  fun `copies are counted by name across expansions`() {
    val charmander151 = pokemon("Charmander", Pokemon151, "4")
    val charmanderObsidian = pokemon("Charmander", ObsidianFlames, "26")

    assertThat(DuplicateRule.check(listOf(charmander151.stack(2), charmanderObsidian.stack(2))))
      .isEqualTo(Validation.Valid)
    assertThat(DuplicateRule.check(listOf(charmander151.stack(3), charmanderObsidian.stack(2))))
      .isEqualTo(invalid)
  }

  @Test
  fun `pokemon with different suffixes are different names`() {
    val cards = listOf(pokemon("Charizard").stack(4), pokemon("Charizard ex").stack(4))

    assertThat(DuplicateRule.check(cards)).isEqualTo(Validation.Valid)
  }

  @Test
  fun `basic energy is unlimited when marked by subtype`() {
    val cards = listOf(energy("Fire Energy", subtypes = listOf("Basic")).stack(20))

    assertThat(DuplicateRule.check(cards)).isEqualTo(Validation.Valid)
  }

  @Test
  fun `basic energy is unlimited when marked by name only`() {
    val cards = listOf(energy("Basic Fire Energy", subtypes = emptyList()).stack(20))

    assertThat(DuplicateRule.check(cards)).isEqualTo(Validation.Valid)
  }

  @Test
  fun `special energy is limited to four`() {
    val jetEnergy = energy("Jet Energy", subtypes = listOf("Special"))

    assertThat(DuplicateRule.check(listOf(jetEnergy.stack(4)))).isEqualTo(Validation.Valid)
    assertThat(DuplicateRule.check(listOf(jetEnergy.stack(5)))).isEqualTo(invalid)
  }

  @Test
  fun `basic pokemon are still limited to four`() {
    assertThat(DuplicateRule.check(listOf(pokemon("Pikachu", subtypes = listOf("Basic")).stack(5))))
      .isEqualTo(invalid)
  }
}
