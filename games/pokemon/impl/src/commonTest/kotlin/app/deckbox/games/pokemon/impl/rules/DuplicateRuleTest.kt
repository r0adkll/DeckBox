package app.deckbox.games.pokemon.impl.rules

import app.deckbox.core.cards.Card
import app.deckbox.core.cards.stack
import app.deckbox.games.api.UncheckedReason
import app.deckbox.games.api.Validation
import app.deckbox.games.api.ValidationIssue
import app.deckbox.games.pokemon.impl.CharizardCards
import app.deckbox.games.pokemon.impl.card
import app.deckbox.games.pokemon.impl.deckOf
import app.deckbox.games.pokemon.impl.energy
import app.deckbox.games.pokemon.impl.incomplete
import app.deckbox.games.pokemon.impl.issues
import app.deckbox.games.pokemon.impl.japanesePokemon
import app.deckbox.games.pokemon.impl.pokemon
import app.deckbox.games.pokemon.impl.trainer
import app.deckbox.games.pokemon.impl.unchecked
import app.deckbox.games.pokemon.impl.unreadable
import assertk.assertThat
import assertk.assertions.isEqualTo
import kotlin.test.Test

class DuplicateRuleTest {

  @Test
  fun `real deck with four copies and six basic energy is valid`() {
    assertThat(DuplicateRule.check(deckOf(CharizardCards))).isEqualTo(Validation.Valid)
  }

  @Test
  fun `empty deck is valid`() {
    assertThat(DuplicateRule.check(deckOf())).isEqualTo(Validation.Valid)
  }

  @Test
  fun `five copies of one card is invalid`() {
    val ultraBall = trainer("Ultra Ball")

    assertThat(DuplicateRule.check(deckOf(ultraBall.stack(5)))).isEqualTo(tooMany("Ultra Ball", 5, ultraBall))
  }

  @Test
  fun `copies are counted by name across expansions`() {
    val charmander151 = pokemon("Charmander", "sv3pt5-4")
    val charmanderObsidian = pokemon("Charmander", "sv3-26")

    assertThat(DuplicateRule.check(deckOf(charmander151.stack(2), charmanderObsidian.stack(2))))
      .isEqualTo(Validation.Valid)
    assertThat(DuplicateRule.check(deckOf(charmander151.stack(3), charmanderObsidian.stack(2))))
      .isEqualTo(tooMany("Charmander", 5, charmander151, charmanderObsidian))
  }

  @Test
  fun `names that differ only in case are one name`() {
    val older = pokemon("Ho-Oh", "neo3-7")
    val newer = pokemon("Ho-oh", "sv1-2")

    assertThat(DuplicateRule.check(deckOf(older.stack(3), newer.stack(2))))
      .isEqualTo(tooMany("Ho-Oh", 5, older, newer))
  }

  @Test
  fun `every name over the limit is reported`() {
    val ultraBall = trainer("Ultra Ball", "sv1-196")
    val nestBall = trainer("Nest Ball", "sv1-181")

    assertThat(DuplicateRule.check(deckOf(ultraBall.stack(5), nestBall.stack(6)))).isEqualTo(
      issues(copyLimit("Ultra Ball", 5, ultraBall), copyLimit("Nest Ball", 6, nestBall)),
    )
  }

  @Test
  fun `pokemon with different suffixes are different names`() {
    val deck = deckOf(pokemon("Charizard").stack(4), pokemon("Charizard ex").stack(4))

    assertThat(DuplicateRule.check(deck)).isEqualTo(Validation.Valid)
  }

  @Test
  fun `basic energy is unlimited when marked by subtype`() {
    val deck = deckOf(energy("Fire Energy", subtypes = listOf("Basic")).stack(20))

    assertThat(DuplicateRule.check(deck)).isEqualTo(Validation.Valid)
  }

  @Test
  fun `basic energy is unlimited when marked by name only`() {
    val deck = deckOf(energy("Basic Fire Energy", subtypes = emptyList()).stack(20))

    assertThat(DuplicateRule.check(deck)).isEqualTo(Validation.Valid)
  }

  @Test
  fun `basic energy is unlimited whichever print comes first`() {
    val marked = energy("Fire Energy", "sve-2", subtypes = listOf("Basic")).stack(10)
    val unmarked = energy("Fire Energy", "base1-98", subtypes = emptyList()).stack(10)

    assertThat(DuplicateRule.check(deckOf(marked, unmarked))).isEqualTo(Validation.Valid)
    assertThat(DuplicateRule.check(deckOf(unmarked, marked))).isEqualTo(Validation.Valid)
  }

  @Test
  fun `special energy is limited to four`() {
    val jetEnergy = energy("Jet Energy", subtypes = listOf("Special"))

    assertThat(DuplicateRule.check(deckOf(jetEnergy.stack(4)))).isEqualTo(Validation.Valid)
    assertThat(DuplicateRule.check(deckOf(jetEnergy.stack(5)))).isEqualTo(tooMany("Jet Energy", 5, jetEnergy))
  }

  @Test
  fun `basic pokemon are still limited to four`() {
    val pikachu = pokemon("Pikachu", subtypes = listOf("Basic"))

    assertThat(DuplicateRule.check(deckOf(pikachu.stack(5)))).isEqualTo(tooMany("Pikachu", 5, pikachu))
  }

  @Test
  fun `a japanese print counts with its english print`() {
    val english = pokemon("Charizard ex", "sv3-125")
    val japanese = japanesePokemon("リザードンex", nameEn = "Charizard ex", id = "sv3_ja-66")

    assertThat(DuplicateRule.check(deckOf(english.stack(2), japanese.stack(2)))).isEqualTo(Validation.Valid)
    assertThat(DuplicateRule.check(deckOf(english.stack(3), japanese.stack(2))))
      .isEqualTo(tooMany("Charizard ex", 5, english, japanese))
  }

  @Test
  fun `four english and four japanese copies without an english name on the japanese print do not pass`() {
    val english = pokemon("Mew ex", "sv3pt5-151")
    val japanese = japanesePokemon("ミュウex", nameEn = null, id = "sv2a_ja-151")

    assertThat(DuplicateRule.check(deckOf(english.stack(4), japanese.stack(4))))
      .isEqualTo(issues(unchecked(UncheckedReason.NoEnglishName, japanese)))
  }

  @Test
  fun `four english and four japanese copies with no english name on either do not pass`() {
    val english = card("Mew ex", "sv3pt5-151", "Pokémon", listOf("Basic"), nameEn = null)
    val japanese = japanesePokemon("ミュウex", nameEn = null, id = "sv2a_ja-151")

    assertThat(DuplicateRule.check(deckOf(english.stack(4), japanese.stack(4))))
      .isEqualTo(issues(unchecked(UncheckedReason.NoEnglishName, english, japanese)))
  }

  @Test
  fun `a card with no english name is unchecked even in one copy`() {
    val japanese = japanesePokemon("ミュウex", nameEn = null)

    assertThat(DuplicateRule.check(deckOf(japanese.stack(1))))
      .isEqualTo(issues(unchecked(UncheckedReason.NoEnglishName, japanese)))
  }

  @Test
  fun `a blank english name is a missing one`() {
    val blank = japanesePokemon("ミュウex", nameEn = " ")

    assertThat(DuplicateRule.check(deckOf(blank.stack(5))))
      .isEqualTo(issues(unchecked(UncheckedReason.NoEnglishName, blank)))
  }

  @Test
  fun `incomplete and unreadable cards are unchecked however many there are`() {
    val incomplete = pokemon("Pikachu", "sv1-1").incomplete()
    val unreadable = pokemon("Mew", "sv1-2").unreadable()

    assertThat(DuplicateRule.check(deckOf(incomplete.stack(5), unreadable.stack(1))))
      .isEqualTo(issues(unchecked(UncheckedReason.Incomplete, incomplete, unreadable)))
  }

  @Test
  fun `known copies over the limit are reported beside an incomplete print`() {
    val known = pokemon("Pikachu", "sv1-1")
    val incomplete = pokemon("Pikachu", "sv1-2").incomplete()

    assertThat(DuplicateRule.check(deckOf(known.stack(5), incomplete.stack(1)))).isEqualTo(
      issues(copyLimit("Pikachu", 5, known), unchecked(UncheckedReason.Incomplete, incomplete)),
    )
  }

  @Test
  fun `a card without a supertype is unchecked`() {
    val unknown = card("Fire Energy", "sve-2", supertype = null, subtypes = listOf("Basic"))

    assertThat(DuplicateRule.check(deckOf(unknown.stack(20))))
      .isEqualTo(issues(unchecked(UncheckedReason.Incomplete, unknown)))
  }

  private fun copyLimit(name: String, actual: Int, vararg cards: Card) =
    ValidationIssue.CopyLimit(name, actual, limit = 4, cards = cards.map { it.key })

  private fun tooMany(name: String, actual: Int, vararg cards: Card) = issues(copyLimit(name, actual, *cards))
}
