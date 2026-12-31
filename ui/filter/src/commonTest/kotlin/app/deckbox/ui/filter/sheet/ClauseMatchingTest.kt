package app.deckbox.ui.filter.sheet

import app.deckbox.backend.contract.search.Clause
import app.deckbox.backend.contract.search.FieldKind
import app.deckbox.backend.contract.search.PokemonFieldIds
import app.deckbox.backend.contract.search.PokemonSearchSchema
import app.deckbox.core.cards.Card
import app.deckbox.ui.filter.sheet.FieldSelection.Range
import app.deckbox.ui.filter.sheet.FieldSelection.Text
import app.deckbox.ui.filter.sheet.FieldSelection.Values
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.hasSize
import assertk.assertions.isEqualTo
import assertk.assertions.isTrue
import kotlin.test.Test

class ClauseMatchingTest {

  private val filters: List<SearchFilter> = listOf(
    SearchFilter(),
    filterOf(PokemonFieldIds.TYPES to Values(setOf("Fire"))),
    filterOf(PokemonFieldIds.TYPES to Values(setOf("Darkness", "Water"))),
    filterOf(PokemonFieldIds.TYPES to Values(setOf("悪"))),
    filterOf(PokemonFieldIds.SUPERTYPE to Values(setOf("Pokémon"))),
    filterOf(PokemonFieldIds.SUBTYPES to Values(setOf("ex", "Item"))),
    filterOf(PokemonFieldIds.RARITY to Values(setOf("Rare Holo"))),
    filterOf(PokemonFieldIds.EXPANSION to Values(setOf("base1"))),
    filterOf(PokemonFieldIds.EXPANSION to Values(setOf("sv3_ja"))),
    filterOf(PokemonFieldIds.WEAKNESSES to Values(setOf("Water", "Grass"))),
    filterOf(PokemonFieldIds.RESISTANCES to Values(setOf("Fighting"))),
    filterOf(PokemonFieldIds.EVOLVES_FROM to Text("CHARM")),
    filterOf(PokemonFieldIds.EVOLVES_FROM to Text("リザード")),
    filterOf(PokemonFieldIds.EVOLVES_FROM to Text("*")),
    filterOf(PokemonFieldIds.HP to Range(min = 120.0)),
    filterOf(PokemonFieldIds.HP to Range(max = 120.0)),
    filterOf(PokemonFieldIds.HP to Range(121.0, 329.0)),
    filterOf(PokemonFieldIds.RETREAT_COST to Range(max = 2.0)),
    filterOf(PokemonFieldIds.ATTACK_COST to Range(max = 0.0)),
    // One attack of Charizard costs less and the other more
    filterOf(PokemonFieldIds.ATTACK_COST to Range(1.0, 3.0)),
    filterOf(PokemonFieldIds.ATTACK_DAMAGE to Range(min = 100.0)),
    filterOf(PokemonFieldIds.ATTACK_DAMAGE to Range(max = 100.0)),
    filterOf(PokemonFieldIds.TYPES to Values(setOf("Fire")), PokemonFieldIds.HP to Range(min = 100.0)),
  )

  @Test
  fun aFilterFindsTheCardsThatItsClausesDo() {
    filters.forEach { filter ->
      val clauses = filter.toClauses(PokemonSearchSchema)
      val expected = AllCards.filter { card -> clauses.all { card.answers(it) } }

      assertThat(AllCards.filter { it.card.matches(filter) }.ids(), "$filter").isEqualTo(expected.ids())
    }
  }

  @Test
  fun aNegatedOrExactClauseMatchesAsOnTheServer() {
    val clauses = listOf(
      Clause.Equals(PokemonFieldIds.EVOLVES_FROM, "Charmeleon"),
      Clause.Equals(PokemonFieldIds.EVOLVES_FROM, "Char"),
      Clause.Not(Clause.Contains(PokemonFieldIds.EVOLVES_FROM, "char")),
      Clause.Not(Clause.Range(PokemonFieldIds.HP, min = 100.0)),
    )

    clauses.forEach { clause ->
      assertThat(AllCards.filter { clause.matches(it.card) }.ids(), "$clause")
        .isEqualTo(AllCards.filter { it.answers(clause) }.ids())
    }
  }

  @Test
  fun aJapaneseCardIsFoundByEnglishValues() {
    val filter = filterOf(
      PokemonFieldIds.TYPES to Values(setOf("Darkness")),
      PokemonFieldIds.EVOLVES_FROM to Text("charmeleon"),
      PokemonFieldIds.ATTACK_DAMAGE to Range(min = 150.0),
    )

    assertThat(AllCards.filter { it.card.matches(filter) }.ids()).containsExactly("sv3_ja-66")
  }

  /** So that a field added to the schema is not forgotten, which would make it match no card. */
  @Test
  fun everyFieldOfTheSchemaIsReadFromACard() {
    PokemonSearchSchema.fields.forEach { field ->
      val selection = when (field.kind) {
        FieldKind.Choice, FieldKind.MultiChoice -> Values(Charizard.texts(field.id).toSet())
        FieldKind.Range -> Range(min = Charizard.numbers(field.id).max())
        FieldKind.Text -> Text(Charizard.texts(field.id).first())
      }
      val filter = filterOf(field.id to selection)

      assertThat(filter.toClauses(PokemonSearchSchema), field.id).hasSize(1)
      assertThat(Charizard.card.matches(filter), field.id).isTrue()
    }
  }

  private fun Card.matches(filter: SearchFilter) = filter.matches(this, PokemonSearchSchema)

  private fun List<IndexedCard>.ids() = map { it.card.key.id }

  /** Design 0002's reference semantics, over the hand-written index and so apart from how a card is read. */
  private fun IndexedCard.answers(clause: Clause): Boolean = when (clause) {
    is Clause.AnyOf -> texts(clause.field).intersect(clause.values.toSet()).isNotEmpty()
    is Clause.Equals -> texts(clause.field).contains(clause.value)
    is Clause.Contains -> texts(clause.field).any { clause.value.lowercase() in it.lowercase() }
    is Clause.Range -> numbers(clause.field).any { number ->
      val min = clause.min
      val max = clause.max
      (min == null || number >= min) && (max == null || number <= max)
    }
    is Clause.Not -> !answers(clause.clause)
  }
}
