package app.deckbox.games.pokemon.impl

import app.deckbox.core.cards.Legality
import app.deckbox.core.cards.stack
import app.deckbox.core.games.Game
import app.deckbox.games.api.DeckBoard
import app.deckbox.games.api.UncheckedReason
import app.deckbox.games.api.Validation
import app.deckbox.games.api.ValidationIssue
import app.deckbox.games.api.validate
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isTrue
import kotlin.test.Test

class PokemonGameDefinitionTest {

  @Test
  fun `the definition is pokemon with one board of 60 cards`() {
    assertThat(PokemonGameDefinition.game).isEqualTo(Game.Pokemon)
    assertThat(PokemonGameDefinition.boards)
      .containsExactly(DeckBoard(id = "main", kind = DeckBoard.Kind.Main, min = 60, max = 60, pickerId = null))
    assertThat(PokemonGameDefinition.capabilities.languages).containsExactly("en", "ja")
  }

  @Test
  fun `the six rules are listed`() {
    assertThat(PokemonGameDefinition.rules.map { it.name }).containsExactly(
      "size-rule",
      "basic-rule",
      "duplicate-rule",
      "ace-spec-rule",
      "radiant-rule",
      "prism-star-rule",
    )
  }

  @Test
  fun `legal deck passes every rule`() {
    assertThat(PokemonGameDefinition.validate(deckOf(CharizardCards))).isEqualTo(Validation.Valid)
  }

  @Test
  fun `every broken rule is reported in rule order`() {
    val ultraBall = trainer("Ultra Ball")

    assertThat(PokemonGameDefinition.validate(deckOf(ultraBall.stack(5))).issues).containsExactly(
      ValidationIssue.DeckSize(actual = 5, min = 60, max = 60),
      ValidationIssue.GameSpecific(PokemonIssueCodes.NO_BASIC_POKEMON, args = emptyList(), cards = emptyList()),
      ValidationIssue.CopyLimit("Ultra Ball", actual = 5, limit = 4, cards = listOf(ultraBall.key)),
    )
  }

  @Test
  fun `deck without cards is invalid`() {
    assertThat(PokemonGameDefinition.validate(deckOf()).isValid).isFalse()
  }

  @Test
  fun `one unchecked card keeps an otherwise legal deck from being valid and is listed once`() {
    val cards = CharizardCards.map { if (it.card.name == "Manaphy") it.copy(card = it.card.incomplete()) else it }
    val manaphy = cards.single { it.card.name == "Manaphy" }.card

    assertThat(PokemonGameDefinition.validate(deckOf(cards)))
      .isEqualTo(issues(unchecked(UncheckedReason.Incomplete, manaphy)))
  }

  @Test
  fun `a deck of only incomplete cards is unchecked and breaks no rule`() {
    val cards = CharizardCards.map { it.copy(card = it.card.incomplete()) }

    assertThat(PokemonGameDefinition.validate(deckOf(cards)))
      .isEqualTo(issues(ValidationIssue.Unchecked(UncheckedReason.Incomplete, cards.map { it.card.key })))
  }

  @Test
  fun `only a value known to mean legal is legal in each format`() {
    assertThat(PokemonGameDefinition.formats.map { it.id }).containsExactly("standard", "expanded", "unlimited")
    PokemonGameDefinition.formats.forEach { format ->
      fun isLegal(value: String) = format.isKnownLegal(
        card("Pikachu", "sv1-1", "Pokémon", listOf("Basic"), legalities = mapOf(format.id to Legality(value))),
      )

      assertThat(isLegal("Legal"), format.id).isTrue()
      assertThat(isLegal("banned"), format.id).isFalse()
      assertThat(isLegal("rotated"), format.id).isFalse()
    }
  }
}
