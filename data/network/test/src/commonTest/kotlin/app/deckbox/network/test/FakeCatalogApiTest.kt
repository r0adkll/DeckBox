package app.deckbox.network.test

import app.deckbox.backend.contract.search.CardQuery
import app.deckbox.core.games.Game
import app.deckbox.network.catalog.CatalogApi
import app.deckbox.network.test.FakeCatalogApi.Call
import assertk.assertFailure
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.hasMessage
import assertk.assertions.isEqualTo
import assertk.assertions.isInstanceOf
import kotlin.test.Test
import kotlin.test.fail
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext

class FakeCatalogApiTest {

  private val api = FakeCatalogApi()

  /** Every call of [CatalogApi], with the record it should leave. */
  private val everyCall: List<Pair<Call, suspend CatalogApi.() -> Result<Any>>> = listOf(
    Call.GetConfig to { getConfig() },
    Call.GetExpansions(Game.Pokemon, "en") to { getExpansions(Game.Pokemon, "en") },
    Call.GetExpansion(Game.Pokemon, "ja", "sv3_ja") to { getExpansion(Game.Pokemon, "ja", "sv3_ja") },
    Call.GetExpansionCards(Game.Pokemon, "en", "base1", 2) to { getExpansionCards(Game.Pokemon, "en", "base1", 2) },
    Call.GetExpansionPrices(Game.Pokemon, "en", "base1") to { getExpansionPrices(Game.Pokemon, "en", "base1") },
    Call.GetCard(Game.Pokemon, "ja", "sv3_ja-66") to { getCard(Game.Pokemon, "ja", "sv3_ja-66") },
    Call.GetCards(Game.Pokemon, "en", Ids) to { getCards(Game.Pokemon, "en", Ids) },
    Call.SearchCards(Game.Lorcana, "en", Query) to { searchCards(Game.Lorcana, "en", Query) },
    Call.GetPrices(Game.Pokemon, "en", Ids) to { getPrices(Game.Pokemon, "en", Ids) },
  )

  @Test
  fun `every call is recorded and returns its scripted success`() = runTest {
    val results = listOf(
      CatalogFixtures.Config.value,
      CatalogFixtures.Expansions.value,
      CatalogFixtures.Expansion.value,
      CatalogFixtures.CardsPage.value,
      CatalogFixtures.Prices.value.copy(missing = emptyList()),
      CatalogFixtures.JapaneseCard.value,
      CatalogFixtures.CardBatch.value,
      CatalogFixtures.CardsPage.value.copy(page = 3),
      CatalogFixtures.Prices.value,
    )
    api.onGetConfig = { Result.success(CatalogFixtures.Config.value) }
    api.onGetExpansions = { Result.success(CatalogFixtures.Expansions.value) }
    api.onGetExpansion = { Result.success(CatalogFixtures.Expansion.value) }
    api.onGetExpansionCards = { Result.success(CatalogFixtures.CardsPage.value) }
    api.onGetExpansionPrices = { Result.success(CatalogFixtures.Prices.value.copy(missing = emptyList())) }
    api.onGetCard = { Result.success(CatalogFixtures.JapaneseCard.value) }
    api.onGetCards = { Result.success(CatalogFixtures.CardBatch.value) }
    api.onSearchCards = { Result.success(CatalogFixtures.CardsPage.value.copy(page = it.query.page)) }
    api.onGetPrices = { Result.success(CatalogFixtures.Prices.value) }

    assertThat(everyCall.map { (_, call) -> api.call().getOrThrow() }).isEqualTo(results)
    assertThat(api.calls).isEqualTo(everyCall.map { (record, _) -> record })
  }

  @Test
  fun `every call returns its scripted failure`() = runTest {
    val failure = Exception("offline")
    api.onGetConfig = { Result.failure(failure) }
    api.onGetExpansions = { Result.failure(failure) }
    api.onGetExpansion = { Result.failure(failure) }
    api.onGetExpansionCards = { Result.failure(failure) }
    api.onGetExpansionPrices = { Result.failure(failure) }
    api.onGetCard = { Result.failure(failure) }
    api.onGetCards = { Result.failure(failure) }
    api.onSearchCards = { Result.failure(failure) }
    api.onGetPrices = { Result.failure(failure) }

    everyCall.forEach { (_, call) -> assertThat(api.call().exceptionOrNull()).isEqualTo(failure) }
    assertThat(api.calls).isEqualTo(everyCall.map { (record, _) -> record })
  }

  @Test
  fun `every unscripted call throws and is still recorded`() = runTest {
    everyCall.forEach { (record, call) ->
      assertFailure { fail("Returned ${api.call()}") }
        .isInstanceOf<IllegalStateException>()
        .hasMessage("FakeCatalogApi has no handler for $record")
    }
    assertThat(api.calls).isEqualTo(everyCall.map { (record, _) -> record })
  }

  @Test
  fun `a handler can answer by argument`() = runTest {
    val cards = CatalogFixtures.CardsPage.value.items.associateBy { it.id }
    api.onGetCard = { call -> cards[call.id]?.let { Result.success(it) } ?: Result.failure(Exception(call.id)) }

    val names = listOf("base1-96", "nope-1", "base1-4").map { id ->
      api.getCard(Game.Pokemon, "en", id).fold({ it.name }, { "no ${it.message}" })
    }

    assertThat(names).containsExactly("Double Colorless Energy", "no nope-1", "Charizard")
  }

  @Test
  fun `calls from several threads are all recorded`() = runTest {
    api.onGetConfig = { Result.success(CatalogFixtures.Config.value) }

    withContext(Dispatchers.Default) {
      repeat(8) { launch { repeat(1_000) { api.getConfig() } } }
    }

    assertThat(api.calls.size).isEqualTo(8_000)
  }

  private companion object {
    val Ids = listOf("base1-4", "nope-1")
    val Query = CardQuery(page = 3)
  }
}
