package app.deckbox.games.pokemon.impl

import app.deckbox.backend.contract.search.Clause
import app.deckbox.backend.contract.search.Operator
import app.deckbox.backend.contract.search.PokemonSearchSchema
import assertk.assertThat
import assertk.assertions.contains
import assertk.assertions.isNotEmpty

/** Fails if the Pokémon schema lacks the clause's field, does not allow its operator, or offers no such value. */
internal fun assertAllowedBySchema(clause: Clause) {
  when (clause) {
    is Clause.AnyOf -> assertAllowed(clause.field, Operator.AnyOf, clause.values)
    is Clause.Contains -> assertAllowed(clause.field, Operator.Contains, listOf(clause.value))
    is Clause.Equals -> assertAllowed(clause.field, Operator.Equals, listOf(clause.value))
    is Clause.Range -> assertAllowed(clause.field, Operator.Range)
    is Clause.Not -> {
      assertAllowedBySchema(clause.clause)
      assertAllowed(clause.clause.field, Operator.Not)
    }
  }
}

private val Clause.field: String
  get() = when (this) {
    is Clause.AnyOf -> field
    is Clause.Contains -> field
    is Clause.Equals -> field
    is Clause.Range -> field
    is Clause.Not -> clause.field
  }

private fun assertAllowed(fieldId: String, operator: Operator, values: List<String> = emptyList()) {
  val field = checkNotNull(PokemonSearchSchema.fields.find { it.id == fieldId }) { "The schema has no field $fieldId" }
  assertThat(field.operators, "operators of $fieldId").contains(operator)
  values.forEach { value ->
    assertThat(value.trim(), "value of $fieldId").isNotEmpty()
    if (field.options.isNotEmpty()) assertThat(field.options, "options of $fieldId").contains(value)
  }
}
