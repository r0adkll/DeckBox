package app.deckbox.db.mapping

import app.deckbox.backend.contract.CardDto
import app.deckbox.backend.contract.GradedPriceDto
import app.deckbox.backend.contract.RawPriceDto
import app.deckbox.backend.contract.TrendDto
import app.deckbox.backend.contract.TrendsDto
import app.deckbox.backend.contract.VariantDto
import app.deckbox.common.test.db.testCatalog
import app.deckbox.core.cards.CardKey
import app.deckbox.core.cards.Price
import app.deckbox.core.cards.PriceTrend
import app.deckbox.core.cards.PriceTrends
import app.deckbox.core.games.Game
import app.deckbox.db.catalog.Card_variants
import app.deckbox.db.catalog.CatalogCard
import app.deckbox.db.catalog.ResultRequest
import app.deckbox.network.test.CatalogFixtures
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isNotNull
import assertk.assertions.isNull
import kotlin.test.Test
import kotlin.time.Instant

/** Design 0001, section 6, and design 0002, "Prices on the wire". */
class CatalogPricesTest {

  private val rawAndGraded = priced(
    raw = listOf(raw(10.0)),
    graded = listOf(graded(500.0)),
    fetchedAt = Fetched1,
    refreshNotBefore = Refresh1,
  )

  // Absent never overwrites

  @Test
  fun aListPageWithRawRowsReplacesThemAndKeepsStoredGradedRows() = testCatalog { dao ->
    dao.saveCards(listOf(rawAndGraded.toCatalogCard(Now)))
    val listed = priced(raw = listOf(raw(12.0)), graded = null, fetchedAt = Fetched2, refreshNotBefore = Refresh2)

    dao.saveResultPage(
      request = ResultRequest(Game.Pokemon, "en", "expansion:base1"),
      page = CatalogFixtures.CardsPage.value.copy(items = listOf(listed)),
      fetchedAt = Now,
    )

    val stored = dao.card(Key).variant()
    assertThat(stored.raw_prices).isEqualTo(listOf(domainRaw(12.0)))
    assertThat(stored.graded_prices).isEqualTo(listOf(domainGraded(500.0)))
    assertThat(stored.prices_fetched_at).isEqualTo(Fetched2)
    assertThat(stored.prices_refresh_not_before).isEqualTo(Refresh2)
    assertThat(dao.card(Key)?.card?.headline_price).isEqualTo(12.0)
  }

  @Test
  fun aCardFetchedWithoutPricesChangesNoPriceColumn() = testCatalog { dao ->
    dao.saveCards(listOf(rawAndGraded.toCatalogCard(Now)))
    val before = dao.card(Key)

    dao.saveCards(listOf(priced(raw = null, graded = null).toCatalogCard(Now)))

    assertThat(dao.card(Key)).isNotNull().isEqualTo(before)
    assertThat(before.variant().raw_prices).isEqualTo(listOf(domainRaw(10.0)))
    assertThat(before.variant().graded_prices).isEqualTo(listOf(domainGraded(500.0)))
    assertThat(before?.card?.headline_price).isEqualTo(10.0)
  }

  @Test
  fun emptyListsReplaceStoredRowsBecauseTheyWereFetched() = testCatalog { dao ->
    dao.saveCards(listOf(rawAndGraded.toCatalogCard(Now)))

    dao.saveCards(listOf(priced(raw = emptyList(), graded = emptyList(), Fetched2).toCatalogCard(Now)))

    val stored = dao.card(Key).variant()
    assertThat(stored.raw_prices).isNotNull().isEmpty()
    assertThat(stored.graded_prices).isNotNull().isEmpty()
    assertThat(dao.card(Key)?.card?.headline_price).isNull()
  }

  // Fetch times

  @Test
  fun theFetchTimeIsTheResponsesAndNotWhenTheCardWasReceived() {
    val rows = rawAndGraded.toCatalogCard(fetchedAt = Now)

    assertThat(rows.card.fetched_at).isEqualTo(Now)
    assertThat(rows.variant().prices_fetched_at).isEqualTo(Fetched1)
    assertThat(rows.toCard()?.variants?.single()?.pricesFetchedAt).isEqualTo(Fetched1)
  }

  @Test
  fun pricesThatWouldHaveNoFetchTimeAreLeftOut() {
    val broken = mapOf(
      "graded without raw" to priced(raw = null, graded = listOf(graded(1.0)), Fetched1, Refresh1),
      "raw without a time" to priced(raw = listOf(raw(1.0)), graded = listOf(graded(1.0)), null, Refresh1),
      "a time without raw" to priced(raw = null, graded = null, Fetched1, Refresh1),
    )
    broken.forEach { (name, card) ->
      val rows = card.toCatalogCard(Now)
      assertThat(rows.variant(), name).isEqualTo(
        rows.variant().copy(
          raw_prices = null,
          graded_prices = null,
          prices_fetched_at = null,
          prices_refresh_not_before = null,
        ),
      )
      assertThat(rows.card.headline_price, name).isNull()
    }
  }

  // Values

  @Test
  fun everyPricePropertyIsMapped() {
    val trends = TrendsDto(
      TrendDto(1.0, 10.0),
      TrendDto(2.0, 20.0),
      TrendDto(3.0, 30.0),
      TrendDto(4.0, 40.0),
      TrendDto(5.0, 50.0),
      TrendDto(6.0, null),
    )
    val domainTrends = PriceTrends(
      PriceTrend(1.0, 10.0),
      PriceTrend(2.0, 20.0),
      PriceTrend(3.0, 30.0),
      PriceTrend(4.0, 40.0),
      PriceTrend(5.0, 50.0),
      PriceTrend(6.0, null),
    )
    val card = priced(
      raw = listOf(
        RawPriceDto("LP", low = 1.0, market = 2.0, currency = "JPY", isPerfect = true, trends = trends),
        RawPriceDto("DM", low = null, market = null, currency = "USD", isSigned = true),
        RawPriceDto("HP", low = null, market = null, currency = "USD", isError = true),
      ),
      graded = listOf(
        GradedPriceDto("CGC", "9.5", 1.0, 2.0, 3.0, 4.0, "JPY", isPerfect = true, trends = trends),
        GradedPriceDto("PSA", "10", null, null, null, null, "USD", isSigned = true),
        GradedPriceDto("BGS", "10", null, null, null, null, "USD", isError = true),
      ),
      fetchedAt = Fetched1,
    )

    val variant = card.toCard().variants.single()

    assertThat(variant.rawPrices.orEmpty()).containsExactly(
      Price.Raw("LP", market = 2.0, low = 1.0, currency = "JPY", trends = domainTrends, isPerfect = true),
      Price.Raw("DM", market = null, low = null, currency = "USD", isSigned = true),
      Price.Raw("HP", market = null, low = null, currency = "USD", isError = true),
    )
    assertThat(variant.gradedPrices.orEmpty()).containsExactly(
      Price.Graded("CGC", "9.5", 4.0, 1.0, 2.0, 3.0, "JPY", trends = domainTrends, isPerfect = true),
      Price.Graded("PSA", "10", null, null, null, null, "USD", isSigned = true),
      Price.Graded("BGS", "10", null, null, null, null, "USD", isError = true),
    )
  }

  @Test
  fun theHeadlinePriceIsTheFirstVariantsThatHasANearMintMarketPrice() {
    val variants = listOf(
      variant("never fetched", raw = null),
      variant("no near mint", raw = listOf(raw(1.0, condition = "LP"))),
      variant("no market", raw = listOf(raw(null))),
      variant("signed", raw = listOf(raw(2.0).copy(isSigned = true))),
      variant("first", raw = listOf(raw(3.0, condition = "DM"), raw(900.0))),
      variant("cheaper", raw = listOf(raw(4.0))),
    )

    val priced = Charizard.copy(variants = variants).toCatalogCard(Now).card
    assertThat(priced.headline_price to priced.headline_currency).isEqualTo(900.0 to "USD")

    val unpriced = Charizard.copy(variants = variants.take(4)).toCatalogCard(Now).card
    assertThat(unpriced.headline_price to unpriced.headline_currency).isEqualTo(null to null)
  }

  @Test
  fun theHeadlinePriceIsInTheCurrencyOfTheCardsMarket() {
    val both = listOf(raw(0.5), raw(50.0).copy(currency = "JPY"))
    for (rows in listOf(both, both.reversed())) {
      val card = Charizard.copy(variants = listOf(variant("holofoil", raw = rows)))

      val japanese = card.copy(language = "ja").toCatalogCard(Now).card
      assertThat(japanese.headline_price to japanese.headline_currency).isEqualTo(50.0 to "JPY")
      val english = card.toCatalogCard(Now).card
      assertThat(english.headline_price to english.headline_currency).isEqualTo(0.5 to "USD")
    }
  }

  private fun CatalogCard?.variant(): Card_variants = checkNotNull(this).variants.single()
}

private val Now = Instant.parse("2030-01-01T00:00:00Z")
private val Fetched1 = Instant.parse("2026-12-01T00:00:00Z")
private val Fetched2 = Instant.parse("2026-12-02T00:00:00Z")
private val Refresh1 = Instant.parse("2026-12-02T12:00:00Z")
private val Refresh2 = Instant.parse("2026-12-03T12:00:00Z")

private val Charizard: CardDto = CatalogFixtures.CardsPage.value.items.first()
private val Key = CardKey("pokemon:en:base1-4")

private fun priced(
  raw: List<RawPriceDto>?,
  graded: List<GradedPriceDto>?,
  fetchedAt: Instant? = null,
  refreshNotBefore: Instant? = null,
): CardDto = Charizard.copy(
  variants = listOf(
    VariantDto(
      name = "holofoil",
      rawPrices = raw,
      gradedPrices = graded,
      pricesFetchedAt = fetchedAt,
      nextPriceRefreshNotBefore = refreshNotBefore,
    ),
  ),
)

private fun variant(name: String, raw: List<RawPriceDto>?) =
  VariantDto(name = name, rawPrices = raw, pricesFetchedAt = Fetched1.takeIf { raw != null })

private fun raw(market: Double?, condition: String = "NM") =
  RawPriceDto(condition, low = null, market = market, currency = "USD")

private fun graded(market: Double) =
  GradedPriceDto("PSA", "10", low = null, mid = null, high = null, market = market, currency = "USD")

private fun domainRaw(market: Double) = Price.Raw("NM", market = market, low = null, currency = "USD")

private fun domainGraded(market: Double) =
  Price.Graded("PSA", "10", market = market, low = null, mid = null, high = null, currency = "USD")
