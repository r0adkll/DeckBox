package app.deckbox.db.catalog

import app.cash.turbine.test
import app.deckbox.core.cards.CardKey
import app.deckbox.core.cards.Price
import app.deckbox.core.games.Game
import assertk.assertFailure
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isInstanceOf
import assertk.assertions.isNull
import kotlin.test.Test
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeout

class SqlDelightCatalogDaoTest {

  private val request = ResultRequest(Game.Pokemon, "en", """name:"a, b" sort:name asc""")

  // Upserts

  @Test
  fun expansionUpsertChangesEveryColumn() = testCatalog {
    dao.saveExpansions(Game.Pokemon, "en", listOf(expansionRow), time1)
    assertThat(dao.expansion(expansionRow.key)).isEqualTo(expansionRow)

    dao.saveExpansions(Game.Pokemon, "en", listOf(changedExpansionRow), time2)

    assertThat(dao.observeExpansions(Game.Pokemon, "en").first().expansions).containsExactly(changedExpansionRow)
  }

  @Test
  fun expansionSyncUpsertChangesItsTime() = testCatalog {
    assertThat(dao.observeExpansions(Game.Pokemon, "en").first().fetchedAt).isNull()

    dao.saveExpansions(Game.Pokemon, "en", emptyList(), time1)
    dao.saveExpansions(Game.Pokemon, "ja", emptyList(), time1)
    dao.saveExpansions(Game.Pokemon, "en", emptyList(), time2)

    assertThat(dao.observeExpansions(Game.Pokemon, "en").first().fetchedAt).isEqualTo(time2)
    assertThat(dao.observeExpansions(Game.Pokemon, "ja").first().fetchedAt).isEqualTo(time1)
  }

  @Test
  fun aSingleExpansionIsCompleteAndLeavesTheListsTime() = testCatalog {
    dao.saveExpansions(Game.Pokemon, "en", emptyList(), time1)

    dao.saveExpansion(expansionRow.copy(is_complete = false, fetched_at = time2))

    assertThat(dao.observeExpansion(expansionRow.key).first()).isEqualTo(expansionRow.copy(fetched_at = time2))
    assertThat(dao.observeExpansions(Game.Pokemon, "en").first().fetchedAt).isEqualTo(time1)
  }

  @Test
  fun anEmptyExpansionListIsObservedWhenItIsStored() = testCatalog {
    dao.observeExpansions(Game.Pokemon, "en").test {
      assertThat(awaitItem()).isEqualTo(ExpansionList(emptyList(), fetchedAt = null))
      dao.saveExpansions(Game.Pokemon, "en", emptyList(), time1)
      assertThat(awaitItem()).isEqualTo(ExpansionList(emptyList(), fetchedAt = time1))
    }
  }

  @Test
  fun cardAndVariantUpsertsChangeEveryColumn() = testCatalog {
    dao.saveCards(listOf(catalogCard))
    assertThat(db.cardsQueries.selectByKeys(listOf(cardRow.key)).executeAsOne()).isEqualTo(cardRow)
    assertThat(db.variants()).containsExactly(variantRow)

    dao.saveCards(listOf(catalogCard.copy(card = changedCardRow, variants = listOf(changedVariantRow))))

    // The new prices hold no near-mint price
    assertThat(db.cardsQueries.selectByKeys(listOf(cardRow.key)).executeAsOne())
      .isEqualTo(changedCardRow.copy(headline_price = null, headline_currency = null))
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

  @Test
  fun savedCardsAreAnnouncedOnceTheyAreStoredAndPricesAreNot() = testCatalog {
    val (a, b, c) = listOf("a", "b", "c").map(::catalogCard)
    dao.saveCards(listOf(a))

    dao.savedCards.test {
      dao.saveCards(listOf(a, b))
      assertThat(awaitItem()).containsExactly(a.card.key, b.card.key)
      assertThat(dao.observeCards(listOf(b.card.key)).first().size).isEqualTo(1)

      dao.saveResultPage(request, 1, count = 1, totalCount = 1, nextPage = null, fetchedAt = time1, cards = listOf(c))
      assertThat(awaitItem()).containsExactly(c.card.key)

      dao.saveCards(emptyList())
      dao.savePrices(listOf(VariantPrices(a.card.key, "a", emptyList(), null, time2, null)))
      expectNoEvents()
    }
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

  // The age of prices

  /** [changedCardRow] and [changedVariantRow], whose prices are of [pricedAt] and whose first one is [market]. */
  private fun changedCard(pricedAt: Instant, market: Double) = CatalogCard(
    card = changedCardRow,
    expansion = expansionRow.copy(key = changedCardRow.expansion_key),
    variants = listOf(changedVariantRow.withRaw(market).copy(prices_fetched_at = pricedAt)),
  )

  private fun changedVariantWithPricesOf(variant: Card_variants) = changedVariantRow.copy(
    raw_prices = variant.raw_prices,
    graded_prices = variant.graded_prices,
    prices_fetched_at = variant.prices_fetched_at,
    prices_refresh_not_before = variant.prices_refresh_not_before,
  )

  @Test
  fun newerPricesReplaceStoredOnes() = testCatalog {
    dao.saveCards(listOf(catalogCard))
    val newer = changedCard(pricedAt = time1 + 1.milliseconds, market = 7.0)

    dao.saveCards(listOf(newer))

    assertThat(db.variants()).containsExactly(newer.variants.single())
    assertThat(db.card()).isEqualTo(changedCardRow.copy(headline_price = 7.0, headline_currency = "USD"))
  }

  @Test
  fun pricesOfTheSameAgeReplaceStoredOnes() = testCatalog {
    dao.saveCards(listOf(catalogCard))
    val sameAge = changedCard(pricedAt = time1, market = 7.0)

    dao.saveCards(listOf(sameAge))

    assertThat(db.variants()).containsExactly(sameAge.variants.single())
    assertThat(db.card()).isEqualTo(changedCardRow.copy(headline_price = 7.0, headline_currency = "USD"))
  }

  @Test
  fun olderPricesAreDroppedAndTheRestOfTheCardIsStored() = testCatalog {
    dao.saveCards(listOf(catalogCard))

    dao.saveCards(listOf(changedCard(pricedAt = time1 - 1.milliseconds, market = 7.0)))

    assertThat(db.variants()).containsExactly(changedVariantWithPricesOf(variantRow))
    assertThat(db.card()).isEqualTo(changedCardRow.copy(headline_price = 100.5, headline_currency = "USD"))
  }

  @Test
  fun absentPricesAreKeptAndTheRestOfTheCardIsStored() = testCatalog {
    dao.saveCards(listOf(catalogCard))

    dao.saveCards(listOf(changedCard(pricedAt = time2, market = 7.0).withoutPrices()))

    assertThat(db.variants()).containsExactly(changedVariantWithPricesOf(variantRow))
    assertThat(db.card()).isEqualTo(changedCardRow.copy(headline_price = 100.5, headline_currency = "USD"))
  }

  @Test
  fun anEmptyPriceListIsOfItsAgeLikeAnyOther() = testCatalog {
    fun nobodySells(at: Instant) = catalogCard.copy(
      variants = listOf(variantRow.copy(raw_prices = emptyList(), graded_prices = emptyList(), prices_fetched_at = at)),
    )
    dao.saveCards(listOf(catalogCard))

    dao.saveCards(listOf(nobodySells(time1 - 1.milliseconds)))
    assertThat(db.variants()).containsExactly(variantRow)

    dao.saveCards(listOf(nobodySells(time2)))
    assertThat(db.variants()).containsExactly(nobodySells(time2).variants.single())
  }

  @Test
  fun eachCardOfABatchIsJudgedByItsOwnAge() = testCatalog {
    val ids = listOf("newer", "older", "absent", "same", "unpriced", "new")
    val stored = ids.dropLast(1).map(::catalogCard)
    dao.saveCards(stored.map { if (it.card.id == "unpriced") it.withoutPrices() else it })

    val incoming = ids.map(::catalogCard).map { card ->
      val pricedAt = when (card.card.id) {
        "newer" -> time2
        "same" -> time1
        else -> time1 - 1.milliseconds
      }
      val priced = card.copy(
        card = card.card.copy(artist = "New"),
        variants = card.variants.map { it.withRaw(7.0).copy(prices_fetched_at = pricedAt) },
      )
      if (card.card.id == "absent") priced.withoutPrices() else priced
    }
    dao.saveResultPage(request, 1, ids.size, ids.size, null, time2, incoming)

    val cards = dao.observeResultCards(request).first()
    assertThat(cards.map { Triple(it.card.id, it.card.headline_price, it.variants.single().prices_fetched_at) })
      .containsExactly(
        Triple("newer", 7.0, time2),
        Triple("older", 100.5, time1),
        Triple("absent", 100.5, time1),
        Triple("same", 7.0, time1),
        Triple("unpriced", 7.0, time1 - 1.milliseconds),
        Triple("new", 7.0, time1 - 1.milliseconds),
      )
    assertThat(cards.map { it.card.artist }.distinct()).containsExactly("New")
  }

  @Test
  fun eachVariantOfACardIsJudgedByItsOwnAge() = testCatalog {
    val first = variantRow.withRaw(10.0).copy(prices_fetched_at = time2)
    val second = variantRow(cardRow.key, "normal", 1).withRaw(20.0)
    dao.saveCards(listOf(catalogCard.copy(variants = listOf(first, second))))

    val older = first.withRaw(1.0).copy(prices_fetched_at = time1)
    val newer = second.withRaw(2.0).copy(prices_fetched_at = time2)
    dao.saveCards(listOf(catalogCard.copy(variants = listOf(older, newer))))

    assertThat(db.variants()).containsExactly(first, newer)
    assertThat(db.card().headline_price, "of the prices that were kept").isEqualTo(10.0)
  }

  @Test
  fun olderPricesAloneAreDropped() = testCatalog {
    dao.saveCards(listOf(catalogCard))

    dao.savePrices(listOf(newPrices.copy(fetchedAt = time1 - 1.milliseconds)))

    assertThat(db.variants()).containsExactly(variantRow)
    assertThat(db.card()).isEqualTo(cardRow)
  }

  // Prices without cards

  private val newPrices = VariantPrices(
    card = cardRow.key,
    variant = variantRow.name,
    rawPrices = checkNotNull(changedVariantRow.raw_prices),
    gradedPrices = emptyList(),
    fetchedAt = time2,
    refreshNotBefore = changedVariantRow.prices_refresh_not_before,
  )

  @Test
  fun pricesAloneChangeOnlyThePriceColumns() = testCatalog {
    dao.saveCards(listOf(catalogCard))

    dao.savePrices(listOf(newPrices))

    assertThat(db.variants()).containsExactly(
      variantRow.copy(
        raw_prices = changedVariantRow.raw_prices,
        graded_prices = emptyList(),
        prices_fetched_at = time2,
        prices_refresh_not_before = changedVariantRow.prices_refresh_not_before,
      ),
    )
    // The new prices hold no unflagged near-mint price
    assertThat(db.cardsQueries.selectByKeys(listOf(cardRow.key)).executeAsOne())
      .isEqualTo(cardRow.copy(headline_price = null, headline_currency = null))
  }

  @Test
  fun absentGradedPricesKeepTheStoredOnes() = testCatalog {
    dao.saveCards(listOf(catalogCard))

    dao.savePrices(listOf(newPrices.copy(gradedPrices = null)))

    assertThat(db.variants().single().graded_prices).isEqualTo(variantRow.graded_prices)
    assertThat(db.variants().single().prices_fetched_at).isEqualTo(time2)
  }

  @Test
  fun theHeadlinePriceIsOfTheFirstStoredVariantThatHasOne() = testCatalog {
    val second = variantRow(cardRow.key, "normal", 1).withRaw(50.0)
    dao.saveCards(listOf(catalogCard.copy(variants = listOf(variantRow.withRaw(null), second))))
    suspend fun headline() = dao.observeCards(listOf(cardRow.key)).first().single().card.headline_price

    dao.savePrices(listOf(newPrices.copy(variant = "normal", rawPrices = second.withRaw(60.0).raw_prices!!)))
    assertThat(headline()).isEqualTo(60.0)

    dao.savePrices(listOf(newPrices.copy(rawPrices = variantRow.withRaw(90.0).raw_prices!!)))
    assertThat(headline()).isEqualTo(90.0)

    // The response lacks the first variant, whose stored price still comes first
    dao.savePrices(listOf(newPrices.copy(variant = "normal", rawPrices = second.withRaw(70.0).raw_prices!!)))
    assertThat(headline()).isEqualTo(90.0)
  }

  @Test
  fun theHeadlinePriceIsInTheCurrencyOfTheCardsMarket() = testCatalog {
    val yen = Price.Raw("NM", market = 50.0, low = null, currency = "JPY")
    val dollars = yen.copy(market = 0.5, currency = "USD")
    val keys = listOf("en", "ja").map { CardKey("pokemon:$it:both") }
    dao.saveCards(
      keys.map { catalogCard.copy(card = cardRow.copy(key = it), variants = listOf(variantRow(it, "holofoil", 0))) },
    )
    for (rows in listOf(listOf(yen, dollars), listOf(dollars, yen))) {
      dao.savePrices(keys.map { newPrices.copy(card = it, rawPrices = rows) })

      assertThat(dao.observeCards(keys).first().map { it.card.headline_price to it.card.headline_currency })
        .containsExactly(0.5 to "USD", 50.0 to "JPY")
    }
  }

  @Test
  fun pricesOfWhatIsNotStoredAreDropped() = testCatalog {
    val keys = listOf(cardRow.key, CardKey("pokemon:en:other"))
    dao.saveCards(listOf(catalogCard))
    val before = dao.observeCards(keys).first()

    dao.savePrices(listOf(newPrices.copy(card = keys.last()), newPrices.copy(variant = "other")))

    assertThat(dao.observeCards(keys).first()).isEqualTo(before)
  }

  private fun Card_variants.withRaw(market: Double?) =
    copy(raw_prices = listOf(Price.Raw("NM", market = market, low = null, currency = "USD")))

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

  @Test
  fun aResultPageIsReadWithoutTheCardsOfEarlierPages() = testCatalog {
    val (a, b, c) = listOf("a", "b", "c").map(::catalogCard)
    assertThat(dao.resultPage(request, 1)).isNull()

    dao.saveResultPage(request, 1, 2, 4, 2, time1, listOf(b, a))
    dao.saveResultPage(request, 2, 2, 4, null, time1, listOf(a, c))
    dao.saveResultPage(request.copy(language = "ja"), 1, 1, 1, null, time1, listOf(c))

    assertThat(dao.resultPage(request, 1)?.cards?.map { it.card.id }).isEqualTo(listOf("b", "a"))
    assertThat(dao.resultPage(request, 2)?.cards?.map { it.card.id }).isEqualTo(listOf("c"))
  }

  @Test
  fun aFirstPageCanReplaceTheWholeSet() = testCatalog {
    val (a, b) = listOf("a", "b").map(::catalogCard)
    val japanese = request.copy(language = "ja")
    dao.saveResultPage(request, 1, 1, 2, 2, time1, listOf(a))
    dao.saveResultPage(request, 2, 1, 2, null, time1, listOf(b))
    dao.saveResultPage(japanese, 2, 1, 2, null, time1, listOf(b))

    dao.saveResultPage(request, 1, 1, 2, 2, time2, listOf(b), removeOthers = true)

    assertThat(dao.observeResultPages(request).first().map { it.page to it.fetched_at }).containsExactly(1 to time2)
    assertThat(dao.observeResultPages(japanese).first().size).isEqualTo(1)
  }

  @Test
  fun resultChangesReportsPagesCardsAndPricesButNotTheStart() = testCatalog {
    dao.saveResultPage(request, 1, 1, 2, 2, time1, listOf(catalogCard))

    dao.resultChanges(request).test {
      expectNoEvents()

      dao.saveResultPage(request, 2, 1, 2, null, time1, listOf(catalogCard("b")))
      awaitItem()
      dao.savePrices(listOf(newPrices))
      awaitItem()
    }
  }

  @Test
  fun resultChangesListensAsSoonAsItIsCollected() = testCatalog {
    coroutineScope {
      val change = async(start = CoroutineStart.UNDISPATCHED) { dao.resultChanges(request).first() }
      // Not through the DAO, which would suspend and give a late listener time to start
      db.resultPagesQueries.deleteByRequest(request.game, request.language, request.request)
      withTimeout(1.seconds) { change.await() }
    }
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
    assertThat(dao.observeExpansions(Game.Pokemon, "en").first().expansions).isEmpty()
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

  private fun CatalogDatabase.card(): Cards = cardsQueries.selectByKeys(listOf(cardRow.key)).executeAsOne()

  private fun CatalogDatabase.variants(card: CardKey = cardRow.key): List<Card_variants> =
    cardVariantsQueries.selectByCards(listOf(card)).executeAsList()
}
