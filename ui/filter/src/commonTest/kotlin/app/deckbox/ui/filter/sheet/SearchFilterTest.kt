package app.deckbox.ui.filter.sheet

import app.deckbox.backend.contract.search.Clause
import app.deckbox.backend.contract.search.FieldKind
import app.deckbox.backend.contract.search.Operator
import app.deckbox.backend.contract.search.PokemonFieldIds
import app.deckbox.backend.contract.search.PokemonSearchSchema
import app.deckbox.backend.contract.search.SearchField
import app.deckbox.backend.contract.search.SearchSchema
import app.deckbox.ui.filter.sheet.FieldSelection.Range
import app.deckbox.ui.filter.sheet.FieldSelection.Text
import app.deckbox.ui.filter.sheet.FieldSelection.Values
import assertk.assertFailure
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isInstanceOf
import assertk.assertions.isTrue
import kotlin.test.Test

class SearchFilterTest {

  private val selections = listOf(Values(setOf("a")), Values(setOf("a", "b")), Range(1.0, 2.0), Text("a"))

  @Test
  fun clausesAreInTheOrderOfTheSchemaWhateverWasSelectedFirst() {
    val types = PokemonFieldIds.TYPES to Values(setOf("Water", "Fire"))
    val hp = PokemonFieldIds.HP to Range(max = 60.0)

    val clauses = filterOf(hp, types).toClauses(PokemonSearchSchema)

    assertThat(clauses).containsExactly(
      Clause.AnyOf(PokemonFieldIds.TYPES, listOf("Fire", "Water")),
      Clause.Range(PokemonFieldIds.HP, max = 60.0),
    )
    assertThat(filterOf(types, hp).toClauses(PokemonSearchSchema)).isEqualTo(clauses)
  }

  @Test
  fun rangesKeepAnOpenBoundOpen() {
    listOf(
      PokemonFieldIds.HP,
      PokemonFieldIds.RETREAT_COST,
      PokemonFieldIds.ATTACK_COST,
      PokemonFieldIds.ATTACK_DAMAGE,
    ).forEach { field ->
      assertThat(filterOf(field to Range(min = 2.0)).toClauses(PokemonSearchSchema), field)
        .containsExactly(Clause.Range(field, min = 2.0, max = null))
      assertThat(filterOf(field to Range(max = 0.0)).toClauses(PokemonSearchSchema), field)
        .containsExactly(Clause.Range(field, min = null, max = 0.0))
    }
  }

  @Test
  fun aBlankSelectionGivesNoClauseAndIsNotKept() {
    val blank = mapOf(
      PokemonFieldIds.TYPES to Values(emptySet()),
      PokemonFieldIds.HP to Range(),
      PokemonFieldIds.EVOLVES_FROM to Text("  "),
    )

    assertThat(SearchFilter(blank).toClauses(PokemonSearchSchema)).isEmpty()
    blank.forEach { (field, selection) ->
      assertThat(filterOf(field to Text("a")).select(field, selection)).isEqualTo(SearchFilter())
    }
  }

  @Test
  fun selectReplacesOneFieldAndNullRemovesIt() {
    val filter = filterOf("a" to Text("1"), "b" to Text("2"))

    assertThat(filter.select("a", Text("3"))).isEqualTo(filterOf("a" to Text("3"), "b" to Text("2")))
    assertThat(filter.select("a", null)).isEqualTo(filterOf("b" to Text("2")))
  }

  @Test
  fun aSelectionTheSchemaCannotExpressGivesNoClause() {
    val filter = filterOf(
      "unknown" to Values(setOf("a")),
      PokemonFieldIds.HP to Text("120"),
      PokemonFieldIds.TYPES to Range(1.0, 2.0),
    )

    assertThat(filter.toClauses(PokemonSearchSchema)).isEmpty()
  }

  @Test
  fun aFieldWithOnlyEqualsTakesOneValue() {
    val schema = SearchSchema("test", listOf(SearchField("field", FieldKind.Choice, setOf(Operator.Equals))))

    assertThat(filterOf("field" to Values(setOf("a"))).toClauses(schema)).containsExactly(Clause.Equals("field", "a"))
    assertThat(filterOf("field" to Values(setOf("a", "b"))).toClauses(schema)).isEmpty()
    assertThat(filterOf("field" to Text(" a ")).toClauses(schema)).containsExactly(Clause.Equals("field", "a"))
  }

  @Test
  fun noClauseUsesAnOperatorTheFieldDoesNotAllow() {
    // Every set of operators, beside the real schema
    val sets = Operator.entries.fold(listOf(emptySet<Operator>())) { sets, operator ->
      sets + sets.map { it + operator }
    }
    val fields = PokemonSearchSchema.fields +
      FieldKind.entries.flatMap { kind -> sets.map { SearchField("$kind $it", kind, it) } }

    fields.forEach { field ->
      selections.forEach { selection ->
        filterOf(field.id to selection).toClauses(SearchSchema("test", listOf(field))).forEach { clause ->
          assertThat(clause.operator in field.operators, "$clause for $field").isTrue()
        }
      }
    }
  }

  @Test
  fun aRangeBoundMustBeFinite() {
    listOf(Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY).forEach { bound ->
      assertFailure { val _ = Range(min = bound) }.isInstanceOf<IllegalArgumentException>()
      assertFailure { val _ = Range(max = bound) }.isInstanceOf<IllegalArgumentException>()
    }
  }

  private val Clause.operator: Operator
    get() = when (this) {
      is Clause.AnyOf -> Operator.AnyOf
      is Clause.Contains -> Operator.Contains
      is Clause.Equals -> Operator.Equals
      is Clause.Not -> Operator.Not
      is Clause.Range -> Operator.Range
    }
}
