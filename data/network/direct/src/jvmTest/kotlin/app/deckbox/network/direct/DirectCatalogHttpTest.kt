package app.deckbox.network.direct

import app.deckbox.backend.contract.search.CardQuery
import app.deckbox.common.test.coroutines.asTestDispatcherProvider
import app.deckbox.core.games.Game
import app.deckbox.infra.secrets.test.FakeSecretStore
import app.deckbox.network.catalog.CatalogApi
import app.deckbox.network.catalog.NoScrydexKeyException
import app.deckbox.network.direct.ScrydexServer.Answer
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEqualTo
import assertk.assertions.isInstanceOf
import assertk.assertions.isTrue
import com.russhwolf.settings.MapSettings
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest

/** Direct mode with the app's own HTTP client and key store, against a server on this machine. */
class DirectCatalogHttpTest {

  private val ledger = FakeCreditLedger()
  private val server = ScrydexServer()

  @AfterTest
  fun stop() = server.close()

  @Test
  fun eachCallSendsItsRequestsAndCountsTheirCost() = runTest {
    server.answer = { path ->
      val page = Regex("[?&]page=([0-9]+)").find(path)?.groupValues?.get(1) ?: "1"
      val body = when {
        "/cards/" in path -> """{"data": $CARD}"""
        path.startsWith("/pokemon/v1/en/expansions?") -> page(EXPANSION, page, total = 201)
        else -> page(CARD, page, total = 101)
      }
      // Not what the app expects, to tell the two apart
      Answer(body, cost = 2)
    }
    val api = directApi(storeWithKey())
    val calls = mapOf<suspend () -> Result<*>, List<String>>(
      suspend { api.getConfig() } to emptyList(),
      suspend { api.getExpansions(Game.Pokemon, "en") } to
        List(3) { "/pokemon/v1/en/expansions?page=${it + 1}&page_size=100" },
      suspend { api.getExpansion(Game.Pokemon, "en", "zz1") } to emptyList(),
      suspend { api.getExpansionCards(Game.Pokemon, "ja", "zz2_ja", page = 2) } to
        listOf("/pokemon/v1/ja/expansions/zz2_ja/cards?include=prices&page=2&page_size=100"),
      suspend { api.getExpansionPrices(Game.Pokemon, "en", "zz1") } to
        List(2) { "/pokemon/v1/en/expansions/zz1/cards?include=prices&page=${it + 1}&page_size=100" },
      suspend { api.getCard(Game.Pokemon, "en", "zz1-7") } to listOf("/pokemon/v1/cards/zz1-7?include=prices"),
      suspend { api.getCards(Game.Pokemon, "en", listOf("zz1-7", "zz1-8")) } to
        listOf("/pokemon/v1/cards?q=id%3Azz1-7%20OR%20id%3Azz1-8&include=prices&page=1&page_size=100"),
      suspend { api.getPrices(Game.Pokemon, "en", listOf("zz1-7")) } to
        listOf("/pokemon/v1/cards?q=id%3Azz1-7&include=prices&page=1&page_size=100"),
      suspend { api.searchCards(Game.Pokemon, "en", CardQuery(page = 2)) } to
        listOf(
          "/pokemon/v1/en/cards?q=-expansion.is_online_only%3Atrue" +
            "&orderBy=-expansion.release_date%2Cexpansion_sort_order&include=prices&page=2&page_size=100",
        ),
    )

    for ((call, paths) in calls) {
      server.requests.clear()
      val before = ledger.spent

      assertThat(call().isSuccess, "$paths").isTrue()

      assertThat(server.requests.map { it.path }).isEqualTo(paths)
      assertThat(ledger.spent - before, "credits of $paths").isEqualTo(2 * paths.size)
    }
  }

  @Test
  fun theKeyIsReadForEachRequest() = runTest {
    server.answer = { Answer("""{"data": $CARD}""", cost = 1) }
    val store = storeWithKey("fake-api-key-4f2a")
    val api = directApi(store)
    suspend fun getCard() = api.getCard(Game.Pokemon, "en", "zz1-7")

    getCard()
    store.save(ScrydexCredentials("other-team-id", "other-fake-key-9b1c"))
    server.requests.clear()
    getCard()
    store.remove()
    val withoutKey = getCard()

    assertThat(server.requests.map { it.teamId to it.apiKey }).containsExactly("other-team-id" to "other-fake-key-9b1c")
    assertThat(withoutKey).failed().isInstanceOf<NoScrydexKeyException>()
    assertThat(ledger.spent).isEqualTo(2)
    assertThat(ledger.reserved).isEqualTo(0)
  }

  /** Also the same key: the user has done something on purpose. Design 0002, amendment 8. */
  @Test
  fun savingAKeyForgetsTheFailures() = runTest {
    server.answer = { Answer("", status = 500, cost = 1) }
    val store = storeWithKey()
    val api = directApi(store)
    suspend fun getCards() = listOf("zz1-7", "zz1-8").forEach { api.getCard(Game.Pokemon, "en", it) }

    repeat(2) { getCards() }
    assertThat(server.requests.size).isEqualTo(2)

    store.save(checkNotNull(store.credentials()))
    repeat(2) { getCards() }
    assertThat(server.requests.size).isEqualTo(4)

    store.check()
    getCards()
    assertThat(server.requests.size).isEqualTo(4)
  }

  /** The pages of one call too. */
  @Test
  fun aKeyRemovedDuringACallIsNotSentAgain() = runTest {
    val store = storeWithKey()
    server.answer = { Answer(page(EXPANSION, page = "1", total = 201), cost = 1) }
    val ledger = object : CreditLedger by ledger {
      override suspend fun settle(reserved: Int, spent: Int) {
        ledger.settle(reserved, spent)
        store.remove()
      }
    }

    val result = directApi(store, ledger).getExpansions(Game.Pokemon, "en")

    assertThat(result).failed().isInstanceOf<NoScrydexKeyException>()
    assertThat(server.requests.size).isEqualTo(1)
    assertThat(this@DirectCatalogHttpTest.ledger.spent).isEqualTo(1)
  }

  private fun TestScope.directApi(
    store: ScrydexCredentialStore,
    ledger: CreditLedger = this@DirectCatalogHttpTest.ledger,
  ): CatalogApi = directCatalogApi(server.api(store), ledger, store.saves)

  private suspend fun TestScope.storeWithKey(apiKey: String = "fake-api-key-4f2a"): ScrydexCredentialStore =
    DesktopScrydexCredentialStore(
      secretStore = FakeSecretStore(),
      checker = { KeyCheck.NotChecked },
      records = ScrydexKeyRecords(MapSettings(), flush = {}),
      scope = backgroundScope,
      dispatchers = asTestDispatcherProvider(),
    ).also { it.save(ScrydexCredentials("fake-team-id", apiKey)) }

  private fun page(item: String, page: String, total: Int) =
    """{"data": [$item], "page": $page, "page_size": 100, "count": 1, "total_count": $total}"""

  private companion object {
    // Invented. See DirectFixtures.kt.
    const val CARD = """{"id": "zz1-7", "name": "Inkwell Moth", "language_code": "EN", "variants": []}"""
    const val EXPANSION = """{"id": "zz1", "name": "Paper Harbor", "language_code": "EN"}"""
  }
}
