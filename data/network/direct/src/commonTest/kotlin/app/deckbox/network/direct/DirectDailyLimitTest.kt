package app.deckbox.network.direct

import app.deckbox.backend.contract.search.CardQuery
import app.deckbox.backend.scrydex.ScrydexCredits
import app.deckbox.backend.scrydex.ScrydexException
import app.deckbox.common.test.time.FakeFatherTime
import app.deckbox.core.games.Game
import app.deckbox.network.catalog.CatalogApi
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEqualTo
import assertk.assertions.isInstanceOf
import assertk.assertions.isTrue
import kotlin.test.Test
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDateTime

/** [DirectCatalogApi] over the count and limit that are stored. */
class DirectDailyLimitTest {

  private val scrydex = FakeScrydexApi()
  private val settings = SavedSettings()
  private val time = FakeFatherTime(LocalDateTime(2026, 12, 31, 12, 0))

  /** Design 0002's table under "Direct mode". */
  @Test
  fun eachCallCountsWhatTheTableSays() = test { api, usage ->
    scrydex.answer = { request ->
      when {
        request.startsWith("expansions") -> expansionPage(request)
        request.startsWith("cards of") -> answerOf(pageOf(card("zz1-7"), page = request.page, totalCount = 101))
        request.startsWith("card ") -> answerOf(card("zz1-7"))
        else -> answerOf(pageOf(card("zz1-7")))
      }
    }
    val costs = listOf<Triple<String, Int, suspend () -> Result<*>>>(
      Triple("config", 0) { api.getConfig() },
      Triple("expansion list", 3) { api.getExpansions() },
      Triple("one expansion", 0) { api.getExpansion(Game.Pokemon, "en", "zz1") },
      Triple("a page of an expansion", 1) { api.getExpansionCards(Game.Pokemon, "en", "zz1", page = 1) },
      Triple("prices of an expansion", 2) { api.getExpansionPrices(Game.Pokemon, "en", "zz1") },
      Triple("one card", 1) { api.getCard("zz1-7") },
      Triple("cards", 1) { api.getCards(Game.Pokemon, "en", List(100) { "zz1-$it" }) },
      Triple("a page of a search", 1) { api.searchCards(Game.Pokemon, "en", CardQuery()) },
      Triple("prices", 1) { api.getPrices(Game.Pokemon, "en", List(100) { "zz1-$it" }) },
    )

    for ((name, credits, call) in costs) {
      val before = usage.observe().value.spentToday
      assertThat(call().isSuccess, name).isTrue()
      assertThat(usage.observe().value.spentToday - before, name).isEqualTo(credits)
    }
  }

  @Test
  fun aFailureCountsToo() = test { api, usage ->
    val charged = ScrydexCredits(cost = 1, remaining = 41)
    scrydex.answer = { Result.failure(ScrydexException.NotFound(charged)) }
    api.getCard("zz1-1")
    scrydex.answer = { Result.failure(ScrydexException.NoAnswer("SocketTimeoutException")) }
    api.getCard("zz1-2")
    assertThat(usage.observe().value.spentToday).isEqualTo(2)

    scrydex.answer = { Result.failure(ScrydexException.NotAccepted(credits = null)) }
    api.getCard("zz1-3")
    scrydex.answer = { Result.failure(ScrydexException.Unreachable("UnknownHostException")) }
    api.getCard("zz1-4")
    assertThat(usage.observe().value.spentToday).isEqualTo(2)
  }

  @Test
  fun aCallOfSeveralPagesStopsAtTheLimitAndKeepsThePagesItHas() = test { api, usage ->
    scrydex.answer = ::expansionPage
    usage.dailyCreditLimit = 2

    assertThat(api.getExpansions()).failed().isInstanceOf<DailyCreditLimitReachedException>()
    assertThat(scrydex.sent).containsExactly("expansions en 1")
    // Below the limit, and what is left does not do for the other two pages
    assertThat(usage.observe().value).isEqualTo(DirectUsage(spentToday = 1, limit = 2))

    time.now = LocalDateTime(2027, 1, 1, 0, 0)
    assertThat(api.getExpansions().getOrThrow().map { it.id }).containsExactly("zz1", "zz2", "zz3")
    assertThat(scrydex.sent).containsExactly("expansions en 1", "expansions en 2", "expansions en 3")
    assertThat(usage.observe().value.spentToday).isEqualTo(2)
  }

  @Test
  fun requestsAtTheSameTimeCannotPassTheLimit() = test { api, usage ->
    scrydex.answer = {
      delay(10)
      answerOf(card("zz1-7"))
    }
    usage.dailyCreditLimit = 5

    val answers = List(20) { async { api.getCard("zz1-$it") } }.awaitAll()

    assertThat(answers.count { it.isSuccess }).isEqualTo(5)
    assertThat(answers.mapNotNull { it.exceptionOrNull() }.map { it::class }.distinct())
      .containsExactly(DailyCreditLimitReachedException::class)
    assertThat(scrydex.sent.size).isEqualTo(5)
    assertThat(usage.observe().value.spentToday).isEqualTo(5)
  }

  @Test
  fun aRequestThatRunsIsAlreadySaved() = test { api, _ ->
    lateinit var found: DirectUsage
    scrydex.answer = {
      // The app ends here, and starts again
      found = StoredDirectModeUsage(settings.afterCrash(), {}, time, backgroundScope).observe().value
      answerOf(card("zz1-7"))
    }

    api.getCard("zz1-7")

    assertThat(found.spentToday).isEqualTo(1)
  }

  private fun test(block: suspend TestScope.(CatalogApi, DirectModeUsage) -> Unit) = runTest {
    val usage = StoredDirectModeUsage(settings, settings::flush, time, backgroundScope)
    block(directCatalogApi(scrydex, usage.ledger, fatherTime = time), usage)
  }

  private suspend fun CatalogApi.getCard(id: String) = getCard(Game.Pokemon, "en", id)

  private suspend fun CatalogApi.getExpansions() = getExpansions(Game.Pokemon, "en")

  private fun expansionPage(request: String) =
    answerOf(pageOf(expansion("zz${request.page}"), page = request.page, totalCount = 201))

  private val String.page: Int get() = last().digitToInt()
}
