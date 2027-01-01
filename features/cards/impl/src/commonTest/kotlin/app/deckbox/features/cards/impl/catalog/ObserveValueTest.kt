package app.deckbox.features.cards.impl.catalog

import app.cash.turbine.test
import app.deckbox.backend.contract.CardBatchDto
import app.deckbox.common.test.db.testDatabases
import app.deckbox.common.test.time.FakeFatherTime
import app.deckbox.core.cards.Card
import app.deckbox.core.cards.Stacked
import app.deckbox.core.cards.stack
import app.deckbox.core.catalog.CatalogMode
import app.deckbox.core.pricing.Money
import app.deckbox.core.pricing.Subtotal
import app.deckbox.core.time.nowInstant
import app.deckbox.db.mapping.toCard
import app.deckbox.db.mapping.toCatalogCards
import app.deckbox.features.cards.api.catalog.observeValue
import app.deckbox.network.test.FakeCatalogApi
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import kotlin.test.Test
import kotlin.time.Duration.Companion.hours
import kotlinx.coroutines.flow.MutableStateFlow

/** Design 0004, section 4. The rules of a [app.deckbox.core.pricing.Valuation] have their own tests in `:core`. */
class ObserveValueTest {

  private val api = FakeCatalogApi()
  private val time = FakeFatherTime()
  private val now get() = time.nowInstant()

  @Test
  fun theValueFollowsTheCardsAndTheStoredPricesWithoutACall() = testDatabases { databases ->
    val catalog = StoreCatalogCardRepository(api, databases.catalog, CatalogMode.Backend, time, backgroundScope)
    val cards = MutableStateFlow<List<Stacked<Card>>>(listOf(card(1).toCard().stack(2)))

    catalog.observeValue(cards) { now }.test {
      assertThat(awaitItem().notLoadedCards).isEqualTo(2)

      databases.catalog.saveCards(listOf(card(1, market = 1.5, pricedAt = now)).toCatalogCards(now))
      awaitItem().let {
        assertThat(it.subtotals).containsExactly(Subtotal(Money(300, "USD"), cards = 2))
        assertThat(it.notLoadedCards).isEqualTo(0)
      }

      cards.value = listOf(card(1).toCard().stack(3), card(2).toCard().stack(1))
      awaitItem().let {
        assertThat(it.subtotals).containsExactly(Subtotal(Money(450, "USD"), cards = 3))
        assertThat(it.notLoadedCards).isEqualTo(1)
      }
    }
    assertThat(api.calls).isEmpty()
  }

  /** Design 0004, amendment 3. */
  @Test
  fun aCardIsMissingFromTheReportUntilALaterResponseHasIt() = testDatabases { databases ->
    val catalog = StoreCatalogCardRepository(api, databases.catalog, CatalogMode.Direct, time, backgroundScope)
    val cards = MutableStateFlow<List<Stacked<Card>>>(listOf(card(1).toCard().stack(2)))
    api.onGetCards = { Result.success(CardBatchDto(items = emptyList(), missing = it.ids)) }

    catalog.observeValue(cards) { now }.test {
      assertThat(awaitItem().notLoadedCards).isEqualTo(2)

      // Nothing is stored, so only the report itself can change the value
      catalog.refresh(listOf(key(1)), withPrices = true)
      awaitItem().let {
        assertThat(it.missingCards).isEqualTo(2)
        assertThat(it.notLoadedCards).isEqualTo(0)
      }

      time.pass(1.hours)
      databases.catalog.saveCards(listOf(card(1, market = 1.5, pricedAt = now)).toCatalogCards(now))
      awaitItem().let {
        assertThat(it.pricedCards).isEqualTo(2)
        assertThat(it.missingCards).isEqualTo(0)
      }
    }
  }
}
