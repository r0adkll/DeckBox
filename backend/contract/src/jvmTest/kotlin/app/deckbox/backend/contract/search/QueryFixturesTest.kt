package app.deckbox.backend.contract.search

import app.deckbox.backend.contract.ContractJson
import assertk.assertThat
import assertk.assertions.contains
import assertk.assertions.isEqualTo
import kotlin.test.Test
import kotlinx.serialization.Serializable

/** Checks that the shared query fixtures are queries the server accepts. */
class QueryFixturesTest {

  @Serializable
  private data class QueryFixture(val name: String, val query: CardQuery)

  private val fixtures: List<QueryFixture> = ContractJson.decodeFromString(
    checkNotNull(javaClass.getResource("/search/pokemon-queries.json")).readText(),
  )

  @Test
  fun `names are unique`() {
    assertThat(fixtures.distinctBy { it.name }).isEqualTo(fixtures)
  }

  @Test
  fun `every clause is one the schema allows`() {
    fixtures.forEach { fixture -> fixture.query.clauses.forEach { assertAllowed(it, fixture.name) } }
  }

  private fun assertAllowed(clause: Clause, name: String) {
    val (fieldId, operator) = when (clause) {
      is Clause.AnyOf -> clause.field to Operator.AnyOf
      is Clause.Contains -> clause.field to Operator.Contains
      is Clause.Equals -> clause.field to Operator.Equals
      is Clause.Range -> clause.field to Operator.Range
      is Clause.Not -> return assertAllowed(clause.clause, name)
    }
    val field = PokemonSearchSchema.fields.single { it.id == fieldId }
    assertThat(field.operators, name).contains(operator)
  }
}
