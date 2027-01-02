package app.deckbox.network.demo

import app.deckbox.backend.contract.ContractJson
import app.deckbox.backend.contract.search.CardQuery
import app.deckbox.common.test.time.FakeFatherTime
import app.deckbox.core.games.Game
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEqualTo
import assertk.assertions.isNotEmpty
import kotlin.test.Test
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** The queries that the server and direct mode are tested against. Design 0002, "Search". */
class SharedQueryFixturesTest {

  private val queries: Map<String, CardQuery> = ContractJson.parseToJsonElement(
    checkNotNull(javaClass.getResource("/search/pokemon-queries.json")).readText(),
  ).jsonArray.associate { fixture ->
    fixture.jsonObject.getValue("name").jsonPrimitive.content to
      ContractJson.decodeFromJsonElement<CardQuery>(fixture.jsonObject.getValue("query"))
  }

  private val api = DemoCatalogApi(FakeFatherTime())

  /** So that a screen has something to show for each, in one of the two languages. */
  @Test
  fun `every query is accepted, and all but a few find demo cards`() = runTest {
    val empty = queries.filterValues { query ->
      listOf("en", "ja").all { api.searchCards(Game.Pokemon, it, query).getOrThrow().items.isEmpty() }
    }

    assertThat(queries.keys).isNotEmpty()
    assertThat(empty.keys.toList()).containsExactly(
      "name exact",
      "name with a quotation mark",
      "name with an asterisk",
      "name with a backslash",
      "subtype with two spellings",
      "rarity with two spellings",
      "subtype that the mapper adds",
      "beyond the bounds of the schema",
      "third page",
    )
  }

  @Test
  fun `queries find the cards they describe`() = runTest {
    val expected = mapOf(
      "name contains" to listOf(
        "sv3-26",
        "sv3-27",
        "sv3-125",
        "sv3-223",
        "base1-4",
        "base1-24",
        "base1-46",
      ),
      "values with spaces and accents" to listOf("base1-1", "base1-2", "base1-4", "base1-15"),
      "weakness and resistance" to listOf("base1-4"),
      "evolves from contains" to listOf("sv3-27", "sv3-125", "sv3-223", "base1-4", "base1-24"),
      "evolves from equals" to listOf("sv3-125", "sv3-223", "base1-4"),
      "hp at least" to listOf(
        "sv3-3", "sv3-42", "sv3-66", "sv3-110", "sv3-125", "sv3-156", "sv3-164", "sv3-223", "sv3-225",
        "base1-2", "base1-4", "base1-6", "base1-15",
      ),
      "hp exactly" to listOf("base1-4"),
      "attack cost at most" to listOf("sv3-80"),
    )

    expected.forEach { (name, ids) ->
      val found = api.searchCards(Game.Pokemon, "en", queries.getValue(name)).getOrThrow().items.map { it.id }
      assertThat(found, name).isEqualTo(ids)
    }
  }
}
