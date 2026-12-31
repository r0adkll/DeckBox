package app.deckbox.backend.contract.search

import app.deckbox.backend.contract.ContractJson
import assertk.assertFailure
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isInstanceOf
import assertk.assertions.isTrue
import kotlin.test.Test
import kotlinx.serialization.SerializationException
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject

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
  fun `a contains clause has the expected shape and round trips when also negated`() {
    val query = CardQuery(
      clauses = listOf(
        Clause.Contains(PokemonFieldIds.EVOLVES_FROM, "char"),
        Clause.Not(Clause.Contains(PokemonFieldIds.EVOLVES_FROM, "*_%")),
      ),
    )

    val json = ContractJson.encodeToString(query)

    val expected = """
      {
        "clauses": [
          { "type": "contains", "field": "evolvesFrom", "value": "char" },
          { "type": "not", "clause": { "type": "contains", "field": "evolvesFrom", "value": "*_%" } }
        ]
      }
    """
    assertThat(ContractJson.parseToJsonElement(json)).isEqualTo(ContractJson.parseToJsonElement(expected))
    assertThat(ContractJson.decodeFromString<CardQuery>(json)).isEqualTo(query)
  }

  @Test
  fun `a stated direction is sent and round trips whether or not it is the default`() {
    Sort.entries.forEach { sort ->
      listOf(true, false).forEach { descending ->
        val query = CardQuery(sort = sort, descending = descending)
        val json = ContractJson.encodeToString(query)

        assertThat(ContractJson.parseToJsonElement(json).jsonObject["descending"])
          .isEqualTo(JsonPrimitive(descending))
        assertThat(ContractJson.decodeFromString<CardQuery>(json)).isEqualTo(query)
      }
    }
  }

  @Test
  fun `a null direction is left out`() {
    val query = CardQuery(sort = Sort.Price, descending = null)

    assertThat(ContractJson.encodeToString(query)).isEqualTo("""{"sort":"price"}""")
  }

  @Test
  fun `a query written without a direction still decodes`() {
    val json = """{"clauses":[{"type":"equals","field":"evolvesFrom","value":"Pikachu"}],"sort":"name","page":2}"""

    assertThat(ContractJson.decodeFromString<CardQuery>(json)).isEqualTo(
      CardQuery(
        clauses = listOf(Clause.Equals(PokemonFieldIds.EVOLVES_FROM, "Pikachu")),
        sort = Sort.Name,
        descending = null,
        page = 2,
      ),
    )
  }

  @Test
  fun `each sort keeps its wire name and has its default direction`() {
    assertThat(Sort.entries.map { ContractJson.encodeToString(it) to it.descendingByDefault }).containsExactly(
      "\"release\"" to true,
      "\"name\"" to false,
      "\"number\"" to false,
      "\"price\"" to true,
    )
  }

  @Test
  fun `the direction of a query is the stated one or else the default of its sort`() {
    Sort.entries.forEach { sort ->
      assertThat(CardQuery(sort = sort).isDescending, sort.name).isEqualTo(sort.descendingByDefault)
      assertThat(CardQuery(sort = sort, descending = true).isDescending, sort.name).isTrue()
      assertThat(CardQuery(sort = sort, descending = false).isDescending, sort.name).isFalse()
    }
  }

  @Test
  fun `an unknown clause or sort does not decode`() {
    listOf(
      """{"clauses":[{"type":"near","field":"hp"}]}""",
      """{"sort":"popularity"}""",
    ).forEach { json ->
      assertFailure { val _ = ContractJson.decodeFromString<CardQuery>(json) }.isInstanceOf<SerializationException>()
    }
  }
}
