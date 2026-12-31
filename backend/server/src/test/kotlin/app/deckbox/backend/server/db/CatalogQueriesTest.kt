// Copyright 2026, Drew Heavner and the Deckbox project contributors
// SPDX-License-Identifier: Apache-2.0

package app.deckbox.backend.server.db

import app.deckbox.backend.contract.ContractJson
import app.deckbox.backend.contract.GradedPriceDto
import app.deckbox.backend.contract.RawPriceDto
import app.deckbox.backend.server.db.migrations.Card_variants
import app.deckbox.backend.server.db.migrations.Cards
import app.deckbox.backend.server.db.migrations.Expansions
import assertk.assertThat
import assertk.assertions.contains
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isNotEqualTo
import assertk.assertions.isNull
import java.sql.SQLException
import java.time.LocalDate
import java.time.OffsetDateTime
import kotlin.test.Test
import kotlin.test.assertFailsWith

private val Monday = OffsetDateTime.parse("2027-01-04T08:00:00Z")
private val Tuesday = Monday.plusDays(1)

private val RawPrices = listOf(RawPriceDto(condition = "NM", low = null, market = 12.34, currency = "USD"))
private val GradedPrices = listOf(
  GradedPriceDto(company = "PSA", grade = "9.5", low = 1.0, mid = null, high = 3.0, market = 2.0, currency = "USD"),
)

class CatalogQueriesTest {
  @Test
  fun `an expansion round trips and is updated in place`() = databaseTest { database ->
    val expansion = expansion("ja").copy(name_en = "Base", release_date = LocalDate.of(1996, 10, 20), total = 102)
    database.upsert(expansion)
    assertThat(database.expansionsQueries.selectExpansion("pokemon", "ja", "base1").executeAsOne())
      .isEqualTo(expansion)

    val updated = expansion.copy(name = "拡張パック", name_en = null, total = null, updated_at = Tuesday)
    database.upsert(updated)
    assertThat(database.expansionsQueries.selectExpansion("pokemon", "ja", "base1").executeAsOne()).isEqualTo(updated)
  }

  @Test
  fun `a card round trips and keeps its key when it is updated`() = databaseTest { database ->
    database.upsert(expansion("en"))
    val key = database.upsert(card("en"))
    assertThat(database.cardsQueries.selectCard("pokemon", "en", "base1-4").executeAsOne())
      .isEqualTo(card("en").copy(card_key = key))

    val updated = card("en").copy(name = "Charizard ex", rarity = null, sort_order = 7, updated_at = Tuesday)
    assertThat(database.upsert(updated)).isEqualTo(key)
    assertThat(database.cardsQueries.selectCard("pokemon", "en", "base1-4").executeAsOne())
      .isEqualTo(updated.copy(card_key = key))
  }

  @Test
  fun `one id in two languages is two cards`() = databaseTest { database ->
    val keys = listOf("en", "ja").map { language ->
      database.upsert(expansion(language))
      database.upsert(card(language).copy(name = "name in $language"))
    }

    assertThat(keys[0]).isNotEqualTo(keys[1])
    assertThat(database.cardsQueries.selectCard("pokemon", "en", "base1-4").executeAsOne().name)
      .isEqualTo("name in en")
    assertThat(database.cardsQueries.selectCard("pokemon", "ja", "base1-4").executeAsOne().name)
      .isEqualTo("name in ja")
    assertThat(database.cardsQueries.selectCard("lorcana", "en", "base1-4").executeAsOneOrNull()).isNull()
  }

  @Test
  fun `a raw-only upsert does not clear stored graded prices`() = databaseTest { database ->
    val card = database.insertCard()
    val id = database.upsertVariant(card, raw = RawPrices, graded = GradedPrices, fetchedAt = Monday)
    val newer = RawPrices.map { it.copy(low = 10.0, market = 11.0) }

    assertThat(database.upsertVariant(card, raw = newer, graded = null, fetchedAt = Tuesday)).isEqualTo(id)

    val stored = database.cardVariantsQueries.selectVariants(card).executeAsOne()
    assertThat(stored.rawPrices()).isEqualTo(newer)
    assertThat(stored.gradedPrices()).isEqualTo(GradedPrices)
    assertThat(stored.prices_fetched_at!!.toInstant()).isEqualTo(Tuesday.toInstant())
    assertThat(stored.next_price_refresh_not_before!!.toInstant()).isEqualTo(Tuesday.plusDays(1).toInstant())
  }

  @Test
  fun `an upsert without prices keeps the stored ones and their time`() = databaseTest { database ->
    val card = database.insertCard()
    database.upsertVariant(card, raw = RawPrices, graded = GradedPrices, fetchedAt = Monday)
    val before = database.cardVariantsQueries.selectVariants(card).executeAsOne()

    database.upsertVariant(card, raw = null, graded = null, fetchedAt = null)

    assertThat(database.cardVariantsQueries.selectVariants(card).executeAsOne()).isEqualTo(before)
  }

  @Test
  fun `an empty price list replaces the stored one`() = databaseTest { database ->
    val card = database.insertCard()
    database.upsertVariant(card, raw = RawPrices, graded = GradedPrices, fetchedAt = Monday)

    database.upsertVariant(card, raw = emptyList(), graded = emptyList(), fetchedAt = Tuesday)

    val stored = database.cardVariantsQueries.selectVariants(card).executeAsOne()
    assertThat(stored.rawPrices()!!).isEmpty()
    assertThat(stored.gradedPrices()!!).isEmpty()
  }

  @Test
  fun `raw prices without a time are refused`() = databaseTest { database ->
    val card = database.insertCard()

    val failure = assertFailsWith<SQLException> {
      database.upsertVariant(card, raw = RawPrices, graded = null, fetchedAt = null)
    }

    assertThat(failure.message!!).contains("raw_prices_have_a_time")
  }

  @Test
  fun `facets are replaced as a whole`() = databaseTest { database ->
    val card = database.insertCard()
    database.cardFacetsQueries.insertFacet(card, "types", "Fire", null)
    database.cardFacetsQueries.insertFacet(card, "hp", "120", 120.0)

    database.transaction {
      database.cardFacetsQueries.deleteFacets(card)
      database.cardFacetsQueries.insertFacet(card, "hp", "*", null)
      database.cardFacetsQueries.insertFacet(card, "attackCost", null, 2.0)
    }

    val facets = database.cardFacetsQueries.selectFacets(card).executeAsList()
    assertThat(facets.map { listOf(it.field_, it.text_value, it.number_value) })
      .containsExactly(listOf("attackCost", null, 2.0), listOf("hp", "*", null))
  }

  @Test
  fun `a deleted card takes its variants and facets with it`() = databaseTest { database ->
    val card = database.insertCard()
    database.upsertVariant(card, raw = RawPrices, graded = null, fetchedAt = Monday)
    database.cardFacetsQueries.insertFacet(card, "types", "Fire", null)

    execute("DELETE FROM cards")

    assertThat(database.cardVariantsQueries.selectVariants(card).executeAsList()).isEmpty()
    assertThat(database.cardFacetsQueries.selectFacets(card).executeAsList()).isEmpty()
  }

  @Test
  fun `the latest raw page replaces the one before`() = databaseTest { database ->
    database.upsert(expansion("en"))
    val queries = database.syncPagesQueries
    queries.insertPage("pokemon", "en", "base1", 1)
    queries.upsertRawPage("pokemon", "en", "base1", 1, byteArrayOf(1, 2), Monday)
    queries.upsertRawPage("pokemon", "en", "base1", 1, byteArrayOf(0, -1, 31), Tuesday)

    val stored = queries.selectRawPage("pokemon", "en", "base1", 1).executeAsOne()

    assertThat(stored.body_gzip.toList()).isEqualTo(listOf<Byte>(0, -1, 31))
    assertThat(stored.fetched_at.toInstant()).isEqualTo(Tuesday.toInstant())
  }

  @Test
  fun `a page that is known keeps its state`() = databaseTest { database ->
    database.upsert(expansion("en"))
    val queries = database.syncPagesQueries
    queries.insertPage("pokemon", "en", "base1", 1)
    assertThat(queries.selectPage("pokemon", "en", "base1", 1).executeAsOne().status).isEqualTo("due")
    execute("UPDATE sync_pages SET status = 'leased', lease_expires_at = now()")

    queries.insertPage("pokemon", "en", "base1", 1)

    assertThat(queries.selectPage("pokemon", "en", "base1", 1).executeAsOne().status).isEqualTo("leased")
    assertFailsWith<SQLException> { execute("UPDATE sync_pages SET lease_expires_at = NULL") }
  }

  @Test
  fun `a substring of either name can use a trigram index`() = databaseTest {
    // The table is empty, so a scan would be chosen for its cost.
    execute("ALTER DATABASE $name SET enable_seqscan = off")

    for ((column, index) in listOf("name" to "cards_name_trigram", "name_en" to "cards_name_en_trigram")) {
      val plan = strings("EXPLAIN SELECT 1 FROM cards WHERE $column ILIKE '%rizar%'")

      assertThat(plan.joinToString("\n")).contains(index)
    }
  }

  private fun ServerDatabase.insertCard(): Int {
    upsert(expansion("en"))
    return upsert(card("en"))
  }

  private fun ServerDatabase.upsertVariant(
    card: Int,
    raw: List<RawPriceDto>?,
    graded: List<GradedPriceDto>?,
    fetchedAt: OffsetDateTime?,
  ): Int = cardVariantsQueries.upsertVariant(
    card_key = card,
    name = "holofoil",
    position = 0,
    images = "[]",
    attributes = "{}",
    raw_prices = raw?.let { ContractJson.encodeToString(it) },
    graded_prices = graded?.let { ContractJson.encodeToString(it) },
    prices_fetched_at = fetchedAt,
    next_price_refresh_not_before = fetchedAt?.plusDays(1),
  ).executeAsOne()

  private fun Card_variants.rawPrices() =
    raw_prices?.let { ContractJson.decodeFromString<List<RawPriceDto>>(it) }

  private fun Card_variants.gradedPrices() =
    graded_prices?.let { ContractJson.decodeFromString<List<GradedPriceDto>>(it) }
}

private fun expansion(language: String) = Expansions(
  game = "pokemon",
  language = language,
  id = "base1",
  name = "Base",
  name_en = null,
  code = "BS",
  series = "Base",
  type = null,
  total = 102,
  printed_total = 102,
  release_date = null,
  logo = null,
  symbol = null,
  is_online_only = false,
  attributes = "{}",
  updated_at = Monday,
)

private fun card(language: String) = Cards(
  game = "pokemon",
  language = language,
  id = "base1-4",
  card_key = 0,
  expansion_id = "base1",
  name = "リザードン",
  name_en = "Charizard",
  number = "4",
  printed_number = "4/102",
  sort_order = 4,
  rarity = "Rare Holo",
  rarity_code = null,
  artist = "Mitsuhiro Arita",
  rules = "[]",
  images = "[]",
  legalities = """{"unlimited": "Legal"}""",
  attributes = """{"game": "pokemon"}""",
  canonical_incomplete = false,
  updated_at = Monday,
)

private fun ServerDatabase.upsert(row: Expansions) {
  expansionsQueries.upsertExpansion(
    row.game, row.language, row.id, row.name, row.name_en, row.code, row.series, row.type, row.total,
    row.printed_total, row.release_date, row.logo, row.symbol, row.is_online_only, row.attributes, row.updated_at,
  )
}

private fun ServerDatabase.upsert(row: Cards): Int = cardsQueries.upsertCard(
  row.game, row.language, row.id, row.expansion_id, row.name, row.name_en, row.number, row.printed_number,
  row.sort_order, row.rarity, row.rarity_code, row.artist, row.rules, row.images, row.legalities, row.attributes,
  row.canonical_incomplete, row.updated_at,
).executeAsOne()
