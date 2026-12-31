package app.deckbox.db.mapping

import app.deckbox.common.test.db.testCatalog
import app.deckbox.core.cards.Expansion
import app.deckbox.core.cards.ExpansionKey
import app.deckbox.core.games.Game
import app.deckbox.db.catalog.Expansions
import app.deckbox.network.test.CatalogFixtures
import assertk.assertFailure
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEqualTo
import assertk.assertions.isInstanceOf
import kotlin.test.Test
import kotlin.time.Instant
import kotlinx.datetime.LocalDate
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** Design 0001, section 8. */
class CatalogExpansionMapperTest {

  @Test
  fun everyPropertyIsMappedAndTheExtrasAreStoredAsReceived() = testCatalog { dao ->
    val dto = CatalogFixtures.Expansion.value.copy(
      isOnlineOnly = true,
      attributes = buildJsonObject {
        put("block", "Bloom, \"burrow\"")
        put("parent_id", null as String?)
      },
    )
    val row = dto.toExpansionRow(Now)

    assertThat(row).isEqualTo(
      Expansions(
        key = ExpansionKey("pokemon:ja:sv3_ja"),
        game = Game.Pokemon,
        language = "ja",
        id = "sv3_ja",
        name = "黒炎の支配者",
        name_en = "Ruler of the Black Flame",
        code = "SV3",
        series = "Scarlet & Violet",
        type = "core",
        total = 141,
        printed_total = 108,
        release_date = LocalDate(2023, 7, 28),
        logo = "https://logo",
        symbol = "https://symbol",
        is_online_only = true,
        attributes = """{"block":"Bloom, \"burrow\"","parent_id":null}""",
        is_complete = true,
        fetched_at = Now,
      ),
    )

    dao.saveExpansions(Game.Pokemon, "ja", listOf(row), Now)
    val expected = Expansion(
      key = ExpansionKey("pokemon:ja:sv3_ja"),
      name = "黒炎の支配者",
      nameEn = "Ruler of the Black Flame",
      code = "SV3",
      series = "Scarlet & Violet",
      type = "core",
      total = 141,
      printedTotal = 108,
      releaseDate = LocalDate(2023, 7, 28),
      logo = "https://logo",
      symbol = "https://symbol",
      isOnlineOnly = true,
    )
    assertThat(dao.expansion(row.key)?.toExpansion()).isEqualTo(expected)
    assertThat(dto.toExpansion()).isEqualTo(expected)
  }

  @Test
  fun anExpansionOfAnUnknownGameIsRefusedAndLeftOutOfAList() {
    val (base, obsidianFlames) = CatalogFixtures.Expansions.value
    val unknown = base.copy(game = "digimon")

    assertFailure { unknown.toExpansionRow(Now) }.isInstanceOf<IllegalArgumentException>()
    assertThat(listOf(base, unknown, obsidianFlames).toExpansionRows(Now).map { it.id }).containsExactly("base1", "sv3")
  }

  @Test
  fun anExpansionKnownOnlyFromACardIsIncompleteAndNeverReplacesAFullOne() = testCatalog { dao ->
    val card = CatalogFixtures.JapaneseCard.value.toCatalogCard(Now)
    val full = CatalogFixtures.Expansion.value.toExpansionRow(Now)

    dao.saveCards(listOf(card))
    assertThat(dao.expansion(full.key)).isEqualTo(
      full.copy(
        series = null,
        type = null,
        total = null,
        printed_total = null,
        release_date = null,
        logo = null,
        symbol = null,
        is_complete = false,
      ),
    )

    dao.saveExpansions(Game.Pokemon, "ja", listOf(full), Now)
    dao.saveCards(listOf(card))
    assertThat(dao.expansion(full.key)).isEqualTo(full)
  }
}

private val Now = Instant.parse("2030-01-01T00:00:00Z")
