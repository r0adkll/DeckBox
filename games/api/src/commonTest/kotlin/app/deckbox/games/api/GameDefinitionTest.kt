package app.deckbox.games.api

import app.deckbox.core.cards.Card
import app.deckbox.core.cards.CardKey
import app.deckbox.core.cards.Expansion
import app.deckbox.core.decks.DeckContents
import app.deckbox.core.games.Game
import app.deckbox.core.model.Stacked
import assertk.assertFailure
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isInstanceOf
import assertk.assertions.isTrue
import kotlin.test.Test

class GameDefinitionTest {

  private val first = CardKey("lorcana:en:ROJ-1")
  private val second = CardKey("lorcana:en:ROJ-2")
  private val deck = DeckContents(game = Game.Lorcana, format = null, cards = emptyMap())

  @Test
  fun `a deck that meets every rule is valid`() {
    assertThat(definition(Validation.Valid, Validation.Valid).validate(deck)).isEqualTo(Validation.Valid)
    assertThat(Validation.Valid.isValid).isTrue()
  }

  @Test
  fun `issues keep the order of the rules`() {
    val size = ValidationIssue.DeckSize(actual = 59, min = 60, max = null)
    val copies = ValidationIssue.CopyLimit("Elsa", actual = 5, limit = 4, cards = listOf(first))

    val result = definition(Validation(listOf(size)), Validation(listOf(copies))).validate(deck)

    assertThat(result.issues).containsExactly(size, copies)
    assertThat(result.isValid).isFalse()
  }

  @Test
  fun `unchecked cards are listed once per reason after the broken rules`() {
    val size = ValidationIssue.DeckSize(actual = 59, min = 60, max = null)

    val result = definition(
      unchecked(UncheckedReason.Incomplete, listOf(first)),
      Validation(listOf(size)),
      unchecked(UncheckedReason.NoEnglishName, listOf(second)),
      unchecked(UncheckedReason.Incomplete, listOf(first, second)),
    ).validate(deck)

    assertThat(result.issues).containsExactly(
      size,
      ValidationIssue.Unchecked(UncheckedReason.Incomplete, listOf(first, second)),
      ValidationIssue.Unchecked(UncheckedReason.NoEnglishName, listOf(second)),
    )
  }

  @Test
  fun `a deck with only an unchecked card is not valid`() {
    assertThat(definition(unchecked(UncheckedReason.Incomplete, listOf(first))).validate(deck).isValid).isFalse()
  }

  @Test
  fun `a deck of another game is refused`() {
    assertFailure { definition().validate(deck.copy(game = Game.Pokemon)) }.isInstanceOf<IllegalArgumentException>()
  }

  private fun unchecked(reason: UncheckedReason, cards: List<CardKey>) =
    Validation(listOf(ValidationIssue.Unchecked(reason, cards)))

  private fun definition(vararg results: Validation) = object : GameDefinition {
    override val game = Game.Lorcana
    override val capabilities = GameCapabilities(languages = listOf("en"), hasLegalityData = false)
    override val formats = emptyList<DeckFormat>()
    override val boards = emptyList<DeckBoard>()
    override val rules: Set<Rule> = results.mapIndexed { index, result -> FixedRule("rule-$index", result) }.toSet()
    override val filterPresentation = emptyMap<String, FilterPresentation>()
    override val pickers = emptyList<Picker>()
    override fun pickers(card: Card) = emptyList<Picker>()
    override fun picker(id: String): Picker? = null
    override fun sections(board: DeckBoard, cards: List<Stacked<Card>>) = emptyList<DeckSection>()
    override fun counters(contents: DeckContents) = emptyList<DeckCounter>()
    override fun groupExpansions(expansions: List<Expansion>) = emptyList<ExpansionGroup>()
    override fun related(card: Card) = emptyList<RelatedCards>()
    override fun parseText(text: String) = listOf(TextPart.Plain(text))
  }

  private class FixedRule(override val name: String, private val result: Validation) : Rule {
    override fun check(deck: DeckContents): Validation = result
  }
}
