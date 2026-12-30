package app.deckbox.backend.contract.search

import app.deckbox.backend.contract.ContractJson
import assertk.assertFailure
import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isInstanceOf
import kotlin.test.Test
import kotlinx.serialization.SerializationException
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString

class CardQueryTest {

  @Test
  fun `a query with every clause has the expected shape and round trips`() {
    val query = CardQuery(
      text = TextMatch("リザードン", TextMatch.Mode.Prefix),
      clauses = listOf(
        Clause.AnyOf(PokemonFieldIds.TYPES, listOf("Fire", "Water")),
        Clause.Range(PokemonFieldIds.HP, min = 100.5),
        Clause.Equals(PokemonFieldIds.SUPERTYPE, "Pokémon"),
        Clause.Not(Clause.AnyOf(PokemonFieldIds.SUBTYPES, listOf("ex"))),
      ),
      sort = Sort.Price,
      page = 3,
    )

    val json = ContractJson.encodeToString(query)

    val expected = """
      {
        "text": { "text": "リザードン", "mode": "prefix" },
        "clauses": [
          { "type": "anyOf", "field": "types", "values": ["Fire", "Water"] },
          { "type": "range", "field": "hp", "min": 100.5 },
          { "type": "equals", "field": "supertype", "value": "Pokémon" },
          { "type": "not", "clause": { "type": "anyOf", "field": "subtypes", "values": ["ex"] } }
        ],
        "sort": "price",
        "page": 3
      }
    """
    assertThat(ContractJson.parseToJsonElement(json)).isEqualTo(ContractJson.parseToJsonElement(expected))
    assertThat(ContractJson.decodeFromString<CardQuery>(json)).isEqualTo(query)
  }

  @Test
  fun `an empty query asks for the first page in release order`() {
    assertThat(ContractJson.encodeToString(CardQuery())).isEqualTo("{}")
    assertThat(ContractJson.decodeFromString<CardQuery>("{}"))
      .isEqualTo(CardQuery(text = null, clauses = emptyList(), sort = Sort.Release, page = 1))
  }

  @Test
  fun `every sort and text mode round trips`() {
    Sort.entries.forEach { sort ->
      TextMatch.Mode.entries.forEach { mode ->
        val query = CardQuery(text = TextMatch("a", mode), sort = sort)
        assertThat(ContractJson.decodeFromString<CardQuery>(ContractJson.encodeToString(query))).isEqualTo(query)
      }
    }
  }

  @Test
  fun `a range keeps an open bound open`() {
    listOf(
      Clause.Range("hp", min = 10.0),
      Clause.Range("hp", max = 0.0),
      Clause.Range("hp", min = 1.0, max = 2.0),
    ).forEach { range ->
      assertThat(ContractJson.decodeFromString<Clause>(ContractJson.encodeToString<Clause>(range))).isEqualTo(range)
    }
  }

  @Test
  fun `an unknown clause or sort does not decode`() {
    listOf(
      """{"clauses":[{"type":"near","field":"hp"}]}""",
      """{"sort":"popularity"}""",
    ).forEach { json ->
      assertFailure { ContractJson.decodeFromString<CardQuery>(json) }.isInstanceOf<SerializationException>()
    }
  }
}
