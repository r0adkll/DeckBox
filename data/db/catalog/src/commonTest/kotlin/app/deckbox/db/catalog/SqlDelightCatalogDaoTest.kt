package app.deckbox.db.catalog

import app.deckbox.core.cards.CardKey
import app.deckbox.core.games.Game
import assertk.assertFailure
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isInstanceOf
import assertk.assertions.isNull
import kotlin.test.Test
import kotlinx.coroutines.flow.first

class SqlDelightCatalogDaoTest {

  private val request = ResultRequest(Game.Pokemon, "en", """name:"a, b" sort:name asc""")

  // Upserts

  @Test
  fun expansionUpsertChangesEveryColumn() = testCatalog {
    dao.saveExpansions(Game.Pokemon, "en", listOf(expansionRow), time1)
    assertThat(dao.expansion(expansionRow.key)).isEqualTo(expansionRow)

    dao.saveExpansions(Game.Pokemon, "en", listOf(changedExpansionRow), time2)

    assertThat(dao.observeExpansions(Game.Pokemon, "en").first()).containsExactly(changedExpansionRow)
  }

  @Test
  fun expansionSyncUpsertChangesItsTime() = testCatalog {
    assertThat(dao.expansionsFetchedAt(Game.Pokemon, "en")).isNull()

    dao.saveExpansions(Game.Pokemon, "en", emptyList(), time1)
    dao.saveExpansions(Game.Pokemon, "ja", emptyList(), time1)
    dao.saveExpansions(Game.Pokemon, "en", emptyList(), time2)

    assertThat(dao.expansionsFetchedAt(Game.Pokemon, "en")).isEqualTo(time2)
    assertThat(dao.expansionsFetchedAt(Game.Pokemon, "ja")).isEqualTo(time1)
  }

  @Test
  fun cardAndVariantUpsertsChangeEveryColumn() = testCatalog {
    dao.saveCards(listOf(catalogCard))
    assertThat(db.cardsQueries.selectByKeys(listOf(cardRow.key)).executeAsOne()).isEqualTo(cardRow)
    assertThat(db.variants()).containsExactly(variantRow)

    dao.saveCards(listOf(catalogCard.copy(card = changedCardRow, variants = listOf(changedVariantRow))))

    assertThat(db.cardsQueries.selectByKeys(listOf(cardRow.key)).executeAsOne()).isEqualTo(changedCardRow)
    assertThat(db.variants()).containsExactly(changedVariantRow)
  }

  @Test
  fun resultPageUpsertChangesEveryColumnAndReplacesItsCards() = testCatalog {
    val (a, b, c) = listOf("a", "b", "c").map(::catalogCard)
    dao.saveResultPage(request, 1, count = 2, totalCount = 3, nextPage = 2, fetchedAt = time1, cards = listOf(a, b))
    val first = dao.observeResultPages(request).first().single()
    assertThat(first)
      .isEqualTo(Result_pages(first.id, Game.Pokemon, "en", request.request, 1, 2, 3, 2, time1))

    dao.saveResultPage(request, 1, count = 20, totalCount = 30, nextPage = null, time2, cards = listOf(c, b))

    assertThat(dao.observeResultPages(request).first())
      .containsExactly(Result_pages(first.id, Game.Pokemon, "en", request.request, 1, 20, 30, null, time2))
    assertThat(db.resultPagesQueries.selectCardKeys(first.id).executeAsList()).containsExactly(
      Result_page_cards(first.id, c.card.key, 0),
      Result_page_cards(first.id, b.card.key, 1),
    )
  }

  @Test
  fun resultPageCardUpsertChangesItsPosition() = testCatalog {
    dao.saveResultPage(request, 1, 1, 1, null, time1, listOf(catalogCard))
    val row = Result_page_cards(dao.observeResultPages(request).first().single().id, cardRow.key, 7)

    db.resultPagesQueries.upsertCard(row)

    assertThat(db.resultPagesQueries.selectCardKeys(row.page_id).executeAsList()).containsExactly(row)
  }

  // Expansion summaries

  @Test
  fun aSummaryFromACardCreatesAnIncompleteRowButNeverOverwritesOne() = testCatalog {
    dao.saveCards(listOf(catalogCard))
    assertThat(dao.expansion(expansionRow.key)).isEqualTo(expansionRow.copy(is_complete = false))

    dao.saveExpansions(Game.Pokemon, "en", listOf(changedExpansionRow.copy(is_complete = false)), time2)
    dao.saveCards(listOf(catalogCard))

    assertThat(dao.expansion(expansionRow.key)).isEqualTo(changedExpansionRow)
  }

  // Prices

  @Test
  fun aCardWithoutPricesChangesNoPriceColumn() = testCatalog {
    dao.saveCards(listOf(catalogCard))

    dao.saveCards(listOf(catalogCard.withoutPrices()))

    assertThat(dao.observeCards(listOf(cardRow.key)).first().single().card).isEqualTo(cardRow)
    assertThat(db.variants()).containsExactly(variantRow)
  }

  @Test
  fun rawPricesAloneKeepStoredGradedPricesAndReplaceTheHeadlinePrice() = testCatalog {
    dao.saveCards(listOf(catalogCard))
    val rawOnly = changedVariantRow.copy(graded_prices = null)

    dao.saveCards(
      listOf(
        catalogCard.copy(
          card = cardRow.copy(headline_price = null, headline_currency = null),
          variants = listOf(rawOnly),
        ),
      ),
    )

    assertThat(db.variants()).containsExactly(rawOnly.copy(graded_prices = variantRow.graded_prices))
    assertThat(db.cardsQueries.selectByKeys(listOf(cardRow.key)).executeAsOne().headline_price).isNull()
  }

  @Test
  fun gradedPricesAreNotStoredWithoutRawPrices() = testCatalog {
    val gradedOnly = variantRow.copy(raw_prices = null, prices_fetched_at = null)

    dao.saveCards(listOf(catalogCard.copy(variants = listOf(gradedOnly))))

    assertThat(db.variants()).containsExactly(gradedOnly.copy(graded_prices = null))
  }

  @Test
  fun rawPricesWithoutAFetchTimeAreRefused() = testCatalog {
    assertFailure {
      dao.saveCards(listOf(catalogCard.copy(variants = listOf(variantRow.copy(prices_fetched_at = null)))))
    }.isInstanceOf<IllegalArgumentException>()

    assertThat(dao.observeCards(listOf(cardRow.key)).first()).isEmpty()
  }

  // Reading cards

  @Test
  fun cardsAreReadInTheOrderAskedForWithTheirVariantsInOrder() = testCatalog {
    val b = catalogCard("b").let { card ->
      val key = card.card.key
      card.copy(variants = listOf(variantRow(key, "z", 0), variantRow(key, "a", 1)))
    }
    val a = catalogCard("a")
    dao.saveExpansions(Game.Pokemon, "en", listOf(expansionRow), time1)
    dao.saveCards(listOf(a, b))

    val keys = listOf(b.card.key, CardKey("pokemon:en:unknown"), a.card.key)
    assertThat(dao.observeCards(keys).first()).containsExactly(b, a)
  }

  @Test
  fun aVariantTheCardNoLongerHasIsRemoved() = testCatalog {
    val other = variantRow(cardRow.key, "normal", 1)
    dao.saveCards(listOf(catalogCard.copy(variants = listOf(variantRow, other)), catalogCard("other")))

    dao.saveCards(listOf(catalogCard.copy(variants = listOf(other))))

    assertThat(db.variants()).containsExactly(other)
    assertThat(db.variants(CardKey("pokemon:en:other")).size).isEqualTo(1)
  }

  @Test
  fun resultCardsAreInPageAndPositionOrder() = testCatalog {
    val (a, b, c) = listOf("a", "b", "c").map(::catalogCard)
    dao.saveResultPage(request, 2, 1, 3, null, time1, listOf(a))
    dao.saveResultPage(request, 1, 2, 3, 2, time1, listOf(c, b))
    dao.saveResultPage(request.copy(language = "ja"), 1, 1, 1, null, time1, listOf(a))

    assertThat(dao.observeResultCards(request).first().map { it.card.id }).containsExactly("c", "b", "a")
  }

  // Undecodable rows

  @Test
  fun anUndecodableCardIsAbsentAndTheOthersAreRead() = testCatalog {
    val columns = listOf(
      "attributes" to """{"game":"chess"}""",
      "attributes" to "{",
      "images" to "a,b",
      "rules" to "one,two",
      "legalities" to "[]",
      "game" to "chess",
      "expansion_key" to "nope",
    )
    columns.forEach { (column, value) ->
      dao.deleteResultPages(request)
      driver.update("DELETE FROM cards")
      dao.saveResultPage(request, 1, 2, 2, null, time1, listOf(catalogCard("a"), catalogCard("b")))
      driver.update("UPDATE cards SET $column = '$value' WHERE id = 'a'")

      assertThat(dao.observeResultCards(request).first().map { it.card.id }, column).containsExactly("b")
      assertThat(dao.observeCards(listOf(CardKey("pokemon:en:a"))).first(), column).isEmpty()
    }
  }

  @Test
  fun aCardWithAnUndecodableVariantOrExpansionIsAbsent() = testCatalog {
    val (a, b) = listOf("a", "b").map(::catalogCard)
    val keys = listOf(a.card.key, b.card.key)
    dao.saveCards(listOf(a, b))

    driver.update("UPDATE card_variants SET raw_prices = '[{}]' WHERE card_key = 'pokemon:en:a'")
    assertThat(dao.observeCards(keys).first().map { it.card.id }).containsExactly("b")

    driver.update("UPDATE expansions SET release_date = 'soon'")
    assertThat(dao.observeCards(keys).first()).isEmpty()
    assertThat(dao.observeExpansions(Game.Pokemon, "en").first()).isEmpty()
  }

  @Test
  fun savingAnUndecodableCardAgainRepairsIt() = testCatalog {
    dao.saveCards(listOf(catalogCard))
    driver.update("UPDATE cards SET attributes = '{'")

    dao.saveCards(listOf(catalogCard))

    assertThat(dao.observeCards(listOf(cardRow.key)).first().single().card).isEqualTo(cardRow)
  }

  // Foreign keys

  @Test
  fun deletingAResultPageDeletesItsRowsAndKeepsTheCards() = testCatalog {
    dao.saveResultPage(request, 1, 1, 1, null, time1, listOf(catalogCard))

    dao.deleteResultPages(request)

    assertThat(driver.long("SELECT count(*) FROM result_page_cards")).isEqualTo(0L)
    assertThat(dao.observeCards(listOf(cardRow.key)).first().size).isEqualTo(1)
  }

  @Test
  fun deletingACardDeletesItsVariants() = testCatalog {
    dao.saveCards(listOf(catalogCard))

    driver.update("DELETE FROM cards")

    assertThat(db.variants()).isEmpty()
  }

  @Test
  fun foreignKeysAreOnInsideAndOutsideATransaction() = testCatalog {
    assertThat(driver.long("PRAGMA foreign_keys")).isEqualTo(1L)
    db.transaction { assertThat(driver.long("PRAGMA foreign_keys")).isEqualTo(1L) }
  }

  private fun CatalogDatabase.variants(card: CardKey = cardRow.key): List<Card_variants> =
    cardVariantsQueries.selectByCards(listOf(card)).executeAsList()
}
