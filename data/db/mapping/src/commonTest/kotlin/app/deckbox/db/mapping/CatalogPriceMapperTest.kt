package app.deckbox.db.mapping

import app.deckbox.backend.contract.GradedPriceDto
import app.deckbox.backend.contract.PricesDto
import app.deckbox.backend.contract.RawPriceDto
import app.deckbox.backend.contract.VariantPricesDto
import app.deckbox.common.test.db.testCatalog
import app.deckbox.core.cards.CardKey
import app.deckbox.core.cards.Price
import app.deckbox.core.games.Game
import app.deckbox.db.catalog.VariantPrices
import app.deckbox.network.test.CatalogFixtures
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isNotNull
import kotlin.test.Test
import kotlin.time.Instant

/** The responses that carry prices and no cards. Design 0001, section 6, and design 0002, "Prices on the wire". */
class CatalogPriceMapperTest {

  private val key = CardKey("pokemon:en:base1-4")
  private val fetched = Instant.parse("2026-12-30T00:00:00Z")
  private val refresh = Instant.parse("2026-12-31T00:00:00Z")
  private val raw = RawPriceDto("NM", low = 1.0, market = 2.0, currency = "USD")
  private val graded = GradedPriceDto("PSA", "10", low = 1.0, mid = 2.0, high = 3.0, market = 4.0, currency = "USD")

  @Test
  fun everyPriceIsMappedUnderItsCardAndVariant() {
    val prices = PricesDto(
      cards = mapOf(
        "base1-4" to mapOf(
          "holofoil" to VariantPricesDto(listOf(raw), listOf(graded), fetched, refresh),
          "normal" to VariantPricesDto(emptyList(), null, fetched, null),
        ),
      ),
      missing = listOf("base1-999"),
    )

    assertThat(prices.toVariantPrices(Game.Pokemon, "en")).containsExactly(
      VariantPrices(
        card = key,
        variant = "holofoil",
        rawPrices = listOf(Price.Raw("NM", market = 2.0, low = 1.0, currency = "USD")),
        gradedPrices = listOf(
          Price.Graded("PSA", "10", market = 4.0, low = 1.0, mid = 2.0, high = 3.0, currency = "USD"),
        ),
        fetchedAt = fetched,
        refreshNotBefore = refresh,
      ),
      VariantPrices(key, "normal", emptyList(), gradedPrices = null, fetched, refreshNotBefore = null),
    )
  }

  @Test
  fun aVariantWithoutRawPricesOrTheirTimeIsLeftOut() {
    val prices = PricesDto(
      cards = mapOf(
        "base1-4" to mapOf(
          "nothing" to VariantPricesDto(),
          "graded only" to VariantPricesDto(gradedPrices = listOf(graded), pricesFetchedAt = fetched),
          "no time" to VariantPricesDto(rawPrices = listOf(raw)),
        ),
        " " to mapOf("normal" to VariantPricesDto(listOf(raw), null, fetched)),
      ),
    )

    assertThat(prices.toVariantPrices(Game.Pokemon, "en")).isEmpty()
  }

  @Test
  fun aPriceResponseUpdatesTheStoredCard() = testCatalog { dao ->
    val stored = CatalogFixtures.CardsPage.value.items.first().toCatalogCard(fetched)
    val variant = stored.variants.single()
    dao.saveCards(listOf(stored))
    val before = dao.card(key)

    val absent = PricesDto(mapOf("base1-4" to mapOf(variant.name to VariantPricesDto())))
    dao.savePrices(absent.toVariantPrices(Game.Pokemon, "en"))
    assertThat(dao.card(key), "an absent list").isNotNull().isEqualTo(before)

    val response = PricesDto(mapOf("base1-4" to mapOf(variant.name to VariantPricesDto(listOf(raw), null, fetched))))
    dao.savePrices(response.toVariantPrices(Game.Pokemon, "en"))
    assertThat(dao.card(key)?.card?.headline_price).isEqualTo(2.0)
    assertThat(dao.card(key)?.card?.fetched_at).isEqualTo(fetched)
  }
}
