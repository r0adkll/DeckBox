package app.deckbox.backend.scrydex

import app.cash.turbine.test
import assertk.Assert
import assertk.all
import assertk.assertFailure
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.hasSize
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isInstanceOf
import assertk.assertions.isNotNull
import assertk.assertions.isNull
import assertk.assertions.prop
import assertk.assertions.startsWith
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import java.io.IOException
import kotlin.test.Test
import kotlin.time.Instant
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.test.runTest

class KtorScrydexApiTest {

  private class Answer(
    val body: String,
    val status: HttpStatusCode = HttpStatusCode.OK,
    val headers: Map<String, String> = mapOf("x-credits-cost" to "1", "x-credits-remaining" to "41"),
  )

  private val requests = mutableListOf<String>()
  private val sentKeys = mutableListOf<Pair<String?, String?>>()
  private var key: ScrydexKey? = ScrydexKey(teamId = "fake-team", apiKey = "fake-key")
  private var answer: (Int) -> Answer = { Answer(Fixtures.page()) }

  private val api = KtorScrydexApi(
    keySource = { key },
    createClient = {
      val engine = MockEngine { request ->
        requests += request.url.toString().removePrefix("https://api.scrydex.com")
        sentKeys += request.headers["X-Team-ID"] to request.headers["X-Api-Key"]
        val answer = answer(requests.size)
        respond(
          answer.body,
          answer.status,
          headersOf(*answer.headers.map { it.key to listOf(it.value) }.toTypedArray()),
        )
      }
      scrydexHttpClient(engine) {}
    },
  )

  @Test
  fun thePathsAndParameters() = runTest {
    api.expansions("en")
    api.expansions("ja", page = 3)
    api.expansionCards("ja", "zz2_ja", page = 2)
    api.cards("en", q = """name:"*two words*" -types:"Fire"""", orderBy = "-name,hp")
    api.cards("ja", page = 4)
    api.cardsById(listOf("zz1-7", "zz2_ja-3", "zz1-7"))
    answer = { Answer(Fixtures.one(Fixtures.englishCard)) }
    api.card("zz1-7")
    answer = { Answer(Fixtures.usage) }
    api.usage()

    assertThat(requests).containsExactly(
      "/pokemon/v1/en/expansions?page=1&page_size=100",
      "/pokemon/v1/ja/expansions?page=3&page_size=100",
      "/pokemon/v1/ja/expansions/zz2_ja/cards?include=prices&page=2&page_size=100",
      "/pokemon/v1/en/cards?q=name%3A%22%2Atwo%20words%2A%22%20-types%3A%22Fire%22&orderBy=-name%2Chp" +
        "&include=prices&page=1&page_size=100",
      "/pokemon/v1/ja/cards?include=prices&page=4&page_size=100",
      "/pokemon/v1/cards?q=id%3Azz1-7%20OR%20id%3Azz2_ja-3&include=prices&page=1&page_size=100",
      "/pokemon/v1/cards/zz1-7?include=prices",
      "/account/v1/usage",
    )
  }

  /** As when the user enters a key that is not stored yet. */
  @Test
  fun anotherKeyCanBeChecked() = runTest {
    answer = { Answer(Fixtures.usage) }

    key = null
    api.usage(ScrydexKey(teamId = "other-team", apiKey = "other-key"))
    key = ScrydexKey(teamId = "fake-team", apiKey = "fake-key")
    api.usage()

    assertThat(sentKeys).containsExactly("other-team" to "other-key", "fake-team" to "fake-key")
  }

  @Test
  fun aPageWithItsCreditsAndTime() = runTest {
    answer = {
      Answer(
        Fixtures.page(Fixtures.englishCard, Fixtures.japaneseCard, page = 2, totalCount = 201),
        headers = mapOf(
          "X-Credits-Cost" to "1",
          "X-Credits-Remaining" to "41",
          "Date" to "Sat, 03 Feb 2001 04:05:06 GMT",
        ),
      )
    }

    val response = api.expansionCards("en", "zz1", page = 2).getOrThrow()

    assertThat(response.credits).isEqualTo(ScrydexCredits(cost = 1, remaining = 41))
    assertThat(response.answeredAt).isEqualTo(Instant.parse("2001-02-03T04:05:06Z"))
    assertThat(response.value.items.map { it.id }).containsExactly("zz1-7", "zz2_ja-3")
    assertThat(response.value.copy(items = emptyList())).isEqualTo(
      ScrydexPage(items = emptyList(), page = 2, pageSize = 100, count = 2, totalCount = 201),
    )
    assertThat(response.value.nextPage).isEqualTo(3)
  }

  @Test
  fun aTimeThatIsMissingOrCannotBeReadIsNull() = runTest {
    assertThat(api.cards("en").getOrThrow().answeredAt).isNull()

    answer = { Answer(Fixtures.page(), headers = mapOf("Date" to "yesterday")) }
    val response = api.cards("en").getOrThrow()
    assertThat(response.answeredAt).isNull()
    assertThat(response.credits).isEqualTo(ScrydexCredits(cost = null, remaining = null))
  }

  @Test
  fun thereIsNoPageAfterTheLast() {
    fun nextPage(page: Int, totalCount: Int, items: List<Int> = listOf(1)) =
      ScrydexPage(items, page, pageSize = 100, count = items.size, totalCount = totalCount).nextPage

    assertThat(nextPage(page = 1, totalCount = 101)).isEqualTo(2)
    assertThat(nextPage(page = 1, totalCount = 100)).isNull()
    assertThat(nextPage(page = 2, totalCount = 101)).isNull()
    assertThat(nextPage(page = 1, totalCount = 0)).isNull()
    // Otherwise a wrong total would be paid for, page after page
    assertThat(nextPage(page = 2, totalCount = 900, items = emptyList())).isNull()
  }

  @Test
  fun allExpansionPages() = runTest {
    answer = { Answer(Fixtures.page(Fixtures.expansion, totalCount = 201)) }

    api.expansionPages("ja").test {
      repeat(3) { index -> assertThat(awaitItem().getOrThrow().value.page).isEqualTo(index + 1) }
      awaitComplete()
    }

    assertThat(requests).hasSize(3)
  }

  @Test
  fun expansionPagesEndAtAFailureAndCanGoOnFromThere() = runTest {
    answer = { n ->
      if (n == 2) {
        Answer("""{"error": "oops"}""", HttpStatusCode.InternalServerError)
      } else {
        Answer(Fixtures.page(Fixtures.expansion, totalCount = 201))
      }
    }

    api.expansionPages("ja").test {
      assertThat(awaitItem().getOrThrow().value.nextPage).isEqualTo(2)
      assertThat(awaitItem().exceptionOrNull()).isNotNull().isInstanceOf<ScrydexException.Rejected>()
      awaitComplete()
    }
    assertThat(requests).hasSize(2)

    api.expansionPages("ja", firstPage = 2).test {
      assertThat(awaitItem().getOrThrow().value.page).isEqualTo(2)
      assertThat(awaitItem().getOrThrow().value.page).isEqualTo(3)
      awaitComplete()
    }
  }

  @Test
  fun aHundredIdsAreOneRequestAndMoreAreRefused() = runTest {
    val ids = List(101) { "zz1-$it" }

    assertThat(api.cardsById(ids.take(100)).isSuccess).isEqualTo(true)
    assertThat(api.cardsById(ids)).failure<ScrydexException.Refused>()
    assertThat(api.cardsById(emptyList())).failure<ScrydexException.Refused>()
    assertThat(requests).hasSize(1)
  }

  @Test
  fun anIdThatCannotBeOneIsNotSent() = runTest {
    for (id in listOf("", " ", "..", "zz1/7", "zz1 7", "zz1-\"7", "zz1-*", "zz1\\7", "zz1\n7")) {
      assertThat(api.card(id)).failure<ScrydexException.Refused>()
      assertThat(api.cardsById(listOf("zz1-7", id))).failure<ScrydexException.Refused>()
      assertThat(api.expansionCards("en", id)).failure<ScrydexException.Refused>()
    }
    assertThat(api.cards("en", page = 0)).failure<ScrydexException.Refused>()
    assertThat(requests).isEmpty()
  }

  @Test
  fun anIdWithSyntaxInItIsQuotedInAQueryAndEncodedInAPath() = runTest {
    api.cardsById(listOf("zz1-?"))
    api.card("zz1-?")

    assertThat(requests[0]).startsWith("/pokemon/v1/cards?q=id%3A%22zz1-%3F%22&")
    assertThat(requests[1]).isEqualTo("/pokemon/v1/cards/zz1-%3F?include=prices")
  }

  @Test
  fun theKeyIsReadForEachRequest() = runTest {
    api.cards("en")
    key = ScrydexKey(teamId = "other-team", apiKey = "other-key")
    api.cards("en")
    key = null
    assertThat(api.cards("en")).failure<ScrydexException.NoKey>()

    assertThat(sentKeys).containsExactly("fake-team" to "fake-key", "other-team" to "other-key")
  }

  @Test
  fun aKeySourceThatFailsHasNoKey() = runTest {
    val api = KtorScrydexApi(keySource = { throw IOException("LEAK") }, createClient = { error("Nothing is sent") })

    assertThat(api.usage()).failure<ScrydexException.NoKey>()
  }

  @Test
  fun aKeyThatNoHeaderCanHoldIsNotSent() = runTest {
    for (bad in listOf("", "fake këy", "fake\nkey")) {
      key = ScrydexKey(teamId = "fake-team", apiKey = bad)
      assertThat(api.usage()).failure<ScrydexException.NotAccepted>().prop("credits") { it.credits }.isNull()
      key = ScrydexKey(teamId = bad, apiKey = "fake-key")
      assertThat(api.usage()).failure<ScrydexException.NotAccepted>()
    }
    assertThat(requests).isEmpty()
  }

  @Test
  fun everyFailureSaysWhatItCost() = runTest {
    for (status in listOf(400, 401, 403, 404, 429, 500)) {
      answer = { Answer("""{"error": "oops"}""", HttpStatusCode.fromValue(status)) }
      assertThat(api.cards("en")).failure<ScrydexException>()
        .prop("credits") { it.credits }.isEqualTo(ScrydexCredits(cost = 1, remaining = 41))
    }
    answer = { Answer(Fixtures.CREDIT_CAP_HIT, HttpStatusCode.Forbidden) }
    assertThat(api.cards("en")).failure<ScrydexException.CreditCapReached>()
      .prop("credits") { it.credits }.isEqualTo(ScrydexCredits(cost = 1, remaining = 41))

    answer = { Answer("""{"error": "An invented sentence"}""", HttpStatusCode.NotFound) }
    assertThat(api.card("zz1-99")).failure<ScrydexException.NotFound>()
      .prop("credits") { it.credits }.isEqualTo(ScrydexCredits(cost = 1, remaining = 41))

    answer = { Answer(Fixtures.INVALID_CREDENTIALS, HttpStatusCode.Unauthorized, headers = emptyMap()) }
    assertThat(api.card("zz1-7")).failure<ScrydexException.NotAccepted>()
      .prop("credits") { it.credits }.isEqualTo(ScrydexCredits(cost = null, remaining = null))
  }

  @Test
  fun theCreditCapIsACaseOfItsOwn() = runTest {
    val bodies = listOf(
      Fixtures.CREDIT_CAP_HIT,
      """{"error": {"code": "CREDIT_CAP_HIT"}}""",
      """{"error": "An invented sentence", "code": "CREDIT_CAP_HIT"}""",
      """{"error": "CREDIT_CAP_HIT", "code": 403}""",
      """{"error": "FORBIDDEN", "message": "An invented sentence, CREDIT_CAP_HIT."}""",
      """{"error": {"code": "FORBIDDEN", "message": "CREDIT_CAP_HIT: invented"}}""",
    )
    for (body in bodies) {
      answer = { Answer(body, HttpStatusCode.Forbidden) }
      assertThat(api.cards("en")).failure<ScrydexException.CreditCapReached>()
    }

    answer = { Answer("""{"error": "FORBIDDEN"}""", HttpStatusCode.Forbidden) }
    assertThat(api.cards("en")).failure<ScrydexException.Rejected>().prop("code") { it.code }.isEqualTo("FORBIDDEN")
  }

  @Test
  fun tooManyRequests() = runTest {
    answer = {
      Answer(
        body = "",
        status = HttpStatusCode.TooManyRequests,
        headers = mapOf("x-ratelimit-limit" to "100", "x-ratelimit-remaining" to "0", "x-ratelimit-reset" to "7"),
      )
    }

    assertThat(api.cards("en")).failure<ScrydexException.RateLimited>().all {
      prop("limit") { it.limit }.isEqualTo(100)
      prop("remaining") { it.remaining }.isEqualTo(0)
      prop("reset") { it.reset }.isEqualTo(7L)
    }
  }

  @Test
  fun anyOtherStatusKeepsItsCodeButNoText() = runTest {
    key = ScrydexKey(teamId = "faketeam1", apiKey = "fakekey1")
    val codes = mapOf(
      """{"error": "bad_query", "message": "An invented sentence"}""" to "bad_query",
      """{"error": {"message": "An invented sentence", "code": "BROKEN"}}""" to "BROKEN",
      """{"error": "An invented sentence"}""" to null,
      """{"error": {"message": "An invented sentence"}}""" to null,
      // Never what was sent as the key
      """{"error": "fakekey1"}""" to null,
      """{"error": "team_faketeam1"}""" to null,
      """{"error": "bad_query", "code": 400}""" to "bad_query",
      "<html>An invented page</html>" to null,
      "" to null,
    )
    for ((body, code) in codes) {
      answer = { Answer(body, HttpStatusCode.BadRequest) }
      assertThat(api.cards("en", q = "x")).failure<ScrydexException.Rejected>().all {
        prop("status") { it.status }.isEqualTo(400)
        prop("code") { it.code }.isEqualTo(code)
        prop("message") { it.message }.isEqualTo("Scrydex answered 400" + if (code == null) "" else " ($code)")
      }
    }
  }

  @Test
  fun aRedirectIsNotFollowed() = runTest {
    answer = { Answer("", HttpStatusCode.Found, mapOf("Location" to "https://elsewhere.example/")) }

    assertThat(api.cards("en")).failure<ScrydexException.Rejected>().prop("status") { it.status }.isEqualTo(302)
    assertThat(requests).hasSize(1)
  }

  @Test
  fun anAnswerThatCannotBeReadSaysWhatItCost() = runTest {
    for (body in listOf("", "<html>LEAK</html>", "[]", """{"data": null}""", """{"data": [{"name": "LEAK"}]}""")) {
      answer = { Answer(body) }
      assertThat(api.cards("en")).failure<ScrydexException.Unreadable>().all {
        prop("credits") { it.credits }.isEqualTo(ScrydexCredits(cost = 1, remaining = 41))
        prop("message") { it.message }.isEqualTo("Scrydex's answer could not be read")
      }
    }
  }

  /** ScrydexEngineTest has the failures that are known not to have been sent. */
  @Test
  fun aFailureOfAnUnknownKindMayHaveBeenSent() = runTest {
    answer = { throw IOException("LEAK") }

    assertThat(api.cards("en")).failure<ScrydexException.NoAnswer>().all {
      prop("message") { it.message }.isEqualTo("No answer from Scrydex: IOException")
      prop("cause") { it.cause }.isNull()
      prop("credits") { it.credits }.isNull()
    }
    assertThat(requests).hasSize(1)
  }

  @Test
  fun aCancelledCallThrows() = runTest {
    val call = async { api.cards("en") }
    answer = {
      call.cancel()
      throw IOException("canceled")
    }

    assertFailure { call.await() }.isInstanceOf<CancellationException>()
  }

  @Test
  fun aCardThatCannotBeReadIsReportedAndTheOthersStay() = runTest {
    answer = {
      Answer(
        Fixtures.page(
          Fixtures.englishCard,
          """{"id": "zz1-8", "name": {"a": 1}}""",
          """{"name": "No id"}""",
          "null",
          Fixtures.japaneseCard,
          totalCount = 101,
        ),
      )
    }

    val page = api.cards("en").getOrThrow().value

    assertThat(page.items.map { it.id }).containsExactly("zz1-7", "zz2_ja-3")
    assertThat(page.unreadable).containsExactly("zz1-8", null, null)
    assertThat(page.count).isEqualTo(5)
    assertThat(page.nextPage).isEqualTo(2)
  }

  @Test
  fun aPageNeedsOnlyItsItemsAndTotal() = runTest {
    answer = { Answer("""{"data": [${Fixtures.expansion}], "page_size": null, "total_count": "101"}""") }

    assertThat(api.expansions("ja").getOrThrow().value.copy(items = emptyList()))
      .isEqualTo(ScrydexPage(emptyList(), page = 1, pageSize = 100, count = 1, totalCount = 101))
  }

  @Test
  fun whatIsNoLanguageOrAnEmptyQueryIsNotSent() = runTest {
    for (language in listOf("", " ", "EN", "en/expansions", "../..")) {
      assertThat(api.expansions(language)).failure<ScrydexException.Refused>()
      assertThat(api.expansionCards(language, "zz1")).failure<ScrydexException.Refused>()
      assertThat(api.cards(language)).failure<ScrydexException.Refused>()
    }
    for (text in listOf("", "  ")) {
      assertThat(api.cards("en", q = text)).failure<ScrydexException.Refused>()
      assertThat(api.cards("en", orderBy = text)).failure<ScrydexException.Refused>()
    }
    assertThat(requests).isEmpty()
  }

  @Test
  fun theUsage() = runTest {
    answer = { Answer(Fixtures.usage, headers = emptyMap()) }

    val usage = api.usage().getOrThrow().value

    assertThat(usage.totalCreditsConsumed).isEqualTo(12)
    assertThat(usage.creditsRemaining).isEqualTo(34)
    assertThat(usage.allocatedCredits).isEqualTo(46)
    assertThat(usage.overageCreditsConsumed).isEqualTo(0)
    assertThat(usage.creditCap).isEqualTo(46)
    assertThat(usage.periodStart).isEqualTo(Instant.parse("2001-02-03T04:05:06.789Z"))
    assertThat(usage.periodEnd).isEqualTo(Instant.parse("2001-03-03T04:05:06.789Z"))
  }

  private inline fun <reified E : ScrydexException> Assert<Result<*>>.failure(): Assert<E> =
    transform { it.exceptionOrNull() }.isNotNull().isInstanceOf<E>()
}
