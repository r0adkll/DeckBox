package app.deckbox.ui.filter.sheet

import app.deckbox.backend.contract.ContractJson
import app.deckbox.backend.contract.search.CardQuery
import app.deckbox.backend.contract.search.PokemonFieldIds
import app.deckbox.backend.contract.search.PokemonSearchSchema
import app.deckbox.ui.filter.sheet.FieldSelection.Range
import app.deckbox.ui.filter.sheet.FieldSelection.Text
import app.deckbox.ui.filter.sheet.FieldSelection.Values
import assertk.assertThat
import assertk.assertions.isEqualTo
import kotlin.test.Test
import kotlinx.serialization.Serializable

/** The fixtures that the server and direct mode are tested against. Design 0006, Appendix F. */
class SharedQueryFixturesTest {

  @Serializable
  private data class QueryFixture(val name: String, val query: CardQuery)

  private val queries: Map<String, CardQuery> = ContractJson.decodeFromString<List<QueryFixture>>(
    checkNotNull(javaClass.getResource("/search/pokemon-queries.json")).readText(),
  ).associate { it.name to it.query }

  /** What a user selects to send the query of each fixture that a filter can send. */
  private val filters: Map<String, SearchFilter> = mapOf(
    "everything" to SearchFilter(),
    "one type" to filterOf(PokemonFieldIds.TYPES to Values(setOf("Fire"))),
    "several types" to filterOf(PokemonFieldIds.TYPES to Values(setOf("Water", "Fire"))),
    "values with spaces and accents" to filterOf(
      PokemonFieldIds.RARITY to Values(setOf("Rare Holo")),
      PokemonFieldIds.SUBTYPES to Values(setOf("ex", "Stage 2")),
      PokemonFieldIds.SUPERTYPE to Values(setOf("Pokémon")),
    ),
    "expansions" to filterOf(PokemonFieldIds.EXPANSION to Values(setOf("sv3", "base1"))),
    "weakness and resistance" to filterOf(
      PokemonFieldIds.RESISTANCES to Values(setOf("Fighting")),
      PokemonFieldIds.WEAKNESSES to Values(setOf("Water")),
    ),
    "evolves from contains" to filterOf(PokemonFieldIds.EVOLVES_FROM to Text(" char ")),
    "hp at least" to filterOf(PokemonFieldIds.HP to Range(min = 100.0)),
    "hp at most" to filterOf(PokemonFieldIds.HP to Range(max = 60.0)),
    "hp between" to filterOf(PokemonFieldIds.HP to Range(60.0, 340.0)),
    "hp exactly" to filterOf(PokemonFieldIds.HP to Range(120.0, 120.0)),
    "retreat cost at least" to filterOf(PokemonFieldIds.RETREAT_COST to Range(min = 3.0)),
    "retreat cost at most" to filterOf(PokemonFieldIds.RETREAT_COST to Range(max = 1.0)),
    "attack cost at least" to filterOf(PokemonFieldIds.ATTACK_COST to Range(min = 4.0)),
    "attack cost at most" to filterOf(PokemonFieldIds.ATTACK_COST to Range(max = 0.0)),
    "attack damage at least" to filterOf(PokemonFieldIds.ATTACK_DAMAGE to Range(min = 100.0)),
    "attack damage at most" to filterOf(PokemonFieldIds.ATTACK_DAMAGE to Range(max = 30.0)),
    "beyond the bounds of the schema" to filterOf(PokemonFieldIds.ATTACK_DAMAGE to Range(min = 350.0)),
  )

  @Test
  fun `a filter gives the clauses of its fixture`() {
    filters.forEach { (name, filter) ->
      assertThat(CardQuery(clauses = filter.toClauses(PokemonSearchSchema)), name).isEqualTo(queries.getValue(name))
    }
  }
}
