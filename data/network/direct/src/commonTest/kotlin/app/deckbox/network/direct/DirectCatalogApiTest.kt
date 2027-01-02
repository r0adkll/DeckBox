package app.deckbox.network.direct

import app.deckbox.backend.contract.CardDto
import app.deckbox.backend.contract.search.CardQuery
import app.deckbox.backend.contract.search.Clause
import app.deckbox.backend.contract.search.PokemonFieldIds
import app.deckbox.backend.contract.search.TextMatch
import app.deckbox.backend.scrydex.ScrydexException
import app.deckbox.common.test.time.FakeFatherTime
import app.deckbox.core.games.Game
import app.deckbox.core.time.nowInstant
import app.deckbox.network.catalog.CatalogApi
import app.deckbox.network.catalog.RequestRejectedException
import app.deckbox.network.catalog.UnsearchableTextException
import app.deckbox.network.catalog.UnsupportedSearchException
import assertk.Assert
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isInstanceOf
import assertk.assertions.isNotNull
import assertk.assertions.isNull
import assertk.assertions.isTrue
import kotlin.test.Test
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest

/** What each call sends and returns. What it may spend is in [DirectCreditsTest]. */
class DirectCatalogApiTest {

  private val scrydex = FakeScrydexApi()
  private val ledger = FakeCreditLedger()
  private val fatherTime = FakeFatherTime()

  // The requests of design 0002's table, each with its credits

  @Test
  fun theConfigIsBuiltIn() = test { api ->
    val game = api.getConfig().getOrThrow().games.single()

    assertThat(game.game).isEqualTo("pokemon")
    assertThat(game.languages).containsExactly("en", "ja")
    assertThat(game.hasGradedPrices).isEqualTo(false)
    assertSent(credits = 0)
  }

  @Test
  fun theExpansionListIsAllItsPages() = test { api ->
    scrydex.answer = { answerOf(pageOf(expansion("zz${it.last()}"), page = it.last().digitToInt(), totalCount = 201)) }

    val expansions = api.getExpansions(Game.Pokemon, "ja").getOrThrow()

    assertThat(expansions.map { it.id }).containsExactly("zz1", "zz2", "zz3")
    assertThat(expansions.first().updatedAt).isEqualTo(AnsweredAt)
    assertSent("expansions ja 1", "expansions ja 2", "expansions ja 3", credits = 3)
  }

  @Test
  fun aRefreshOfTheExpansionListAsksForAllOfItAgain() = test { api ->
    scrydex.answer = { answerOf(pageOf(expansion("zz1"))) }
    api.getExpansions(Game.Pokemon, "en")
    scrydex.answer = { answerOf(pageOf(expansion("zz1"), expansion("zz2"))) }

    assertThat(api.getExpansions(Game.Pokemon, "en").getOrThrow().map { it.id }).containsExactly("zz1", "zz2")
    assertSent("expansions en 1", "expansions en 1", credits = 2)
  }

  @Test
  fun oneExpansionComesFromTheList() = test { api ->
    scrydex.answer = { answerOf(pageOf(expansion("zz1"), expansion("zz2"))) }

    assertThat(api.getExpansion(Game.Pokemon, "en", "zz2").getOrThrow().id).isEqualTo("zz2")
    assertThat(api.getExpansion(Game.Pokemon, "en", "zz1").getOrThrow().id).isEqualTo("zz1")
    assertThat(api.getExpansion(Game.Pokemon, "en", "zz3").unwrapped())
      .failed().isInstanceOf<ScrydexException.NotFound>()
    assertSent("expansions en 1", credits = 1)
  }

  @Test
  fun aPageOfAnExpansionsCards() = test { api ->
    scrydex.answer = { answerOf(pageOf(card("zz1-7"), page = 2, totalCount = 201)) }

    val page = api.getExpansionCards(Game.Pokemon, "en", "zz1", page = 2).getOrThrow()

    assertThat(page.items.map { it.id }).containsExactly("zz1-7")
    assertThat(page.copy(items = emptyList()).toString())
      .isEqualTo("PageDto(items=[], page=2, pageSize=100, count=1, totalCount=201, nextPage=3)")
    assertSent("cards of en zz1 2", credits = 1)
  }

  @Test
  fun thePricesOfAnExpansionAreAllPagesOfItsCards() = test { api ->
    scrydex.answer = { answerOf(pageOf(card("zz1-${it.last()}"), page = it.last().digitToInt(), totalCount = 101)) }

    val prices = api.getExpansionPrices(Game.Pokemon, "en", "zz1").getOrThrow()

    assertThat(prices.cards.keys.toList()).containsExactly("zz1-1", "zz1-2")
    assertThat(prices.cards.getValue("zz1-1").getValue("normal").rawPrices?.single()?.market).isEqualTo(1.11)
    assertSent("cards of en zz1 1", "cards of en zz1 2", credits = 2)
  }

  @Test
  fun oneCard() = test { api ->
    scrydex.answer = { answerOf(card("zz1-7")) }

    assertThat(api.getCard(Game.Pokemon, "en", "zz1-7").getOrThrow().id).isEqualTo("zz1-7")
    assertSent("card zz1-7", credits = 1)
  }

  @Test
  fun aBatchOfCardsIsOneRequest() = test { api ->
    val ids = List(100) { "zz1-$it" }
    scrydex.answer = { answerOf(pageOf(card("zz1-7"), card("zz1-0"))) }

    val batch = api.getCards(Game.Pokemon, "en", ids).getOrThrow()

    assertThat(batch.items.map { it.id }).containsExactly("zz1-7", "zz1-0")
    assertThat(batch.missing).isEqualTo(ids - listOf("zz1-7", "zz1-0"))
    assertSent("cards ${ids.joinToString()}", credits = 1)
  }

  @Test
  fun aBatchOfPricesIsTheSameRequest() = test { api ->
    scrydex.answer = { answerOf(pageOf(card("zz1-7"))) }

    val prices = api.getPrices(Game.Pokemon, "en", listOf("zz1-7", "zz1-8")).getOrThrow()

    assertThat(prices.cards.getValue("zz1-7").getValue("normal").pricesFetchedAt).isEqualTo(AnsweredAt)
    assertThat(prices.missing).containsExactly("zz1-8")
    assertSent("cards zz1-7, zz1-8", credits = 1)
  }

  @Test
  fun aSearch() = test { api ->
    scrydex.answer = { answerOf(pageOf(card("zz1-7"), page = 2, totalCount = 101)) }

    val query = CardQuery(TextMatch("moth", TextMatch.Mode.Contains), page = 2)
    val page = api.searchCards(Game.Pokemon, "ja", query).getOrThrow()

    assertThat(page.items.map { it.id }).containsExactly("zz1-7")
    assertThat(page.nextPage).isNull()
    assertSent(
      """search ja [name:"*moth*" -expansion.is_online_only:true] """ +
        "[-expansion.release_date,expansion_sort_order] 2",
      credits = 1,
    )
  }

  @Test
  fun whatCannotBeAskedIsNotSent() = test { api ->
    assertThat(api.getCards(Game.Pokemon, "en", emptyList()).getOrThrow().items).isEmpty()
    assertThat(api.getPrices(Game.Pokemon, "en", emptyList()).getOrThrow().cards.toList()).isEmpty()
    val refused = listOf(
      api.getCards(Game.Pokemon, "en", List(101) { "zz1-$it" }),
      api.getExpansions(Game.Lorcana, "en"),
      api.getExpansion(Game.Pokemon, "de", "zz1"),
      api.getCard(Game.Magic, "en", "zz1-7"),
    )
    for (result in refused) assertThat(result).failed().isInstanceOf<RequestRejectedException>()
    assertSent(credits = 0)
    assertThat(ledger.reservations).isEmpty()
  }

  /** As the client does with an id that has a `/`. A screen must not offer to repeat it for a credit. */
  @Test
  fun whatTheClientRefusesCannotBeRetried() = test { api ->
    scrydex.answer = { Result.failure(ScrydexException.Refused("made up")) }

    assertThat(api.getCard(Game.Pokemon, "en", "zz/7")).failed().isInstanceOf<RequestRejectedException>()
    assertThat(api.getExpansionPrices(Game.Pokemon, "en", "z/")).failed().isInstanceOf<RequestRejectedException>()
    assertThat(api.searchCards(Game.Pokemon, "en", CardQuery(page = 0))).failed()
      .isInstanceOf<UnsupportedSearchException>()
    assertThat(ledger.spent).isEqualTo(0)
    assertThat(ledger.reserved).isEqualTo(0)
  }

  @Test
  fun anIdThatCannotBeSentDoesNotStopItsBatch() = test { api ->
    scrydex.answer = { answerOf(pageOf(card("zz1-7"))) }

    val batch = api.getCards(Game.Pokemon, "en", listOf("zz1-7", "zz1 8", "zz1-\"9", "")).getOrThrow()
    assertThat(batch.items.map { it.id }).containsExactly("zz1-7")
    assertThat(batch.missing).containsExactly("zz1 8", "zz1-\"9", "")
    assertSent("cards zz1-7", credits = 1)

    assertThat(api.getPrices(Game.Pokemon, "en", listOf("zz1 8")).getOrThrow().missing).containsExactly("zz1 8")
    assertSent("cards zz1-7", credits = 1)
  }

  /** It is in no list, but a link or an older version could lead to it. */
  @Test
  fun aPocketExpansionEndsAfterOneRequest() = test { api ->
    scrydex.answer = { answerOf(pageOf(card("zp1-7", isOnlineOnly = true), totalCount = 250)) }

    val page = api.getExpansionCards(Game.Pokemon, "en", "zp1", page = 1).getOrThrow()
    assertThat(page.items).isEmpty()
    assertThat(page.nextPage).isNull()

    assertThat(api.getExpansionPrices(Game.Pokemon, "en", "zp1").getOrThrow().cards.toList()).isEmpty()
    assertSent("cards of en zp1 1", "cards of en zp1 1", credits = 2)
  }

  @Test
  fun aSearchThatScrydexCannotAnswerIsNotSent() = test { api ->
    val damage = Clause.Range(PokemonFieldIds.ATTACK_DAMAGE, min = 100.0)

    assertThat(api.searchCards(Game.Pokemon, "en", CardQuery(TextMatch("a*b", TextMatch.Mode.Contains))))
      .failed().isInstanceOf<UnsearchableTextException>()
    assertThat(api.searchCards(Game.Pokemon, "en", CardQuery(clauses = listOf(damage))))
      .failed().isInstanceOf<UnsupportedSearchException>()
    assertSent(credits = 0)
    assertThat(ledger.reservations).isEmpty()
  }

  // What the answers become

  @Test
  fun pricesHaveTheServersTime() = test { api ->
    scrydex.answer = { answerOf(card("zz1-7")) }

    val variant = api.getCard(Game.Pokemon, "en", "zz1-7").getOrThrow().variants.single()

    assertThat(variant.pricesFetchedAt).isEqualTo(AnsweredAt)
    assertThat(variant.nextPriceRefreshNotBefore).isEqualTo(AnsweredAt + 24.hours)
  }

  /** The pages of a call can arrive hours apart, if it failed in between. */
  @Test
  fun eachPageHasItsOwnTime() = test { api ->
    scrydex.answer = { request ->
      val page = request.last().digitToInt()
      answerOf(pageOf(card("zz1-$page"), page = page, totalCount = 101), at = AnsweredAt + page.seconds)
    }

    val prices = api.getExpansionPrices(Game.Pokemon, "en", "zz1").getOrThrow()

    assertThat(prices.cards.values.map { it.getValue("normal").pricesFetchedAt })
      .containsExactly(AnsweredAt + 1.seconds, AnsweredAt + 2.seconds)
  }

  /** Without a time the prices could not be stored, and would be paid for again. */
  @Test
  fun anAnswerWithoutATimeHasThatOfTheDevice() = test { api ->
    scrydex.answer = { answerOf(card("zz1-7"), at = null) }

    val card = api.getCard(Game.Pokemon, "en", "zz1-7").getOrThrow()

    assertThat(card.variants.single().pricesFetchedAt).isEqualTo(fatherTime.nowInstant())
  }

  @Test
  fun gradedPricesAreOfferedOnceTheyWereSeen() = test { api ->
    scrydex.answer = { answerOf(card("zz1-7")) }
    assertThat(api.getCard(Game.Pokemon, "en", "zz1-7").getOrThrow().gradedPrices()).isNull()

    scrydex.answer = { answerOf(pageOf(card("zz1-8"), card("zz1-9", prices = listOf(rawPrice, gradedPrice)))) }
    val page = api.getExpansionCards(Game.Pokemon, "en", "zz1", page = 1).getOrThrow()

    // The plan has them, so for the other card there are none
    assertThat(page.items.map { it.gradedPrices()?.size }).containsExactly(0, 1)
    assertThat(api.getConfig().getOrThrow().games.single().hasGradedPrices).isTrue()
  }

  @Test
  fun pocketIsHidden() = test { api ->
    scrydex.answer = { answerOf(pageOf(expansion("zz1"), expansion("zp1", isOnlineOnly = true))) }
    assertThat(api.getExpansions(Game.Pokemon, "en").getOrThrow().map { it.id }).containsExactly("zz1")
    assertThat(api.getExpansion(Game.Pokemon, "en", "zp1").unwrapped())
      .failed().isInstanceOf<ScrydexException.NotFound>()

    scrydex.answer = { answerOf(pageOf(card("zz1-7"), card("zp1-7", isOnlineOnly = true))) }
    val batch = api.getCards(Game.Pokemon, "en", listOf("zz1-7", "zp1-7")).getOrThrow()
    assertThat(batch.items.map { it.id }).containsExactly("zz1-7")
    assertThat(batch.missing).containsExactly("zp1-7")
    assertThat(api.getExpansionCards(Game.Pokemon, "en", "zz1", page = 1).getOrThrow().items.map { it.id })
      .containsExactly("zz1-7")

    scrydex.answer = { answerOf(card("zp1-7", isOnlineOnly = true)) }
    assertThat(api.getCard(Game.Pokemon, "en", "zp1-7").unwrapped()).failed().isInstanceOf<ScrydexException.NotFound>()
  }

  /** An id is looked up within its language, and the request for it has none. */
  @Test
  fun aCardInAnotherLanguageIsNotThere() = test { api ->
    scrydex.answer = { answerOf(pageOf(card("zz2_ja-3", languageCode = "JA"))) }
    val batch = api.getCards(Game.Pokemon, "en", listOf("zz2_ja-3")).getOrThrow()
    assertThat(batch.items).isEmpty()
    assertThat(batch.missing).containsExactly("zz2_ja-3")

    scrydex.answer = { answerOf(card("zz2_ja-3", languageCode = "JA")) }
    assertThat(api.getCard(Game.Pokemon, "en", "zz2_ja-3").unwrapped())
      .failed().isInstanceOf<ScrydexException.NotFound>()
    assertThat(api.getCard(Game.Pokemon, "ja", "zz2_ja-3").getOrThrow().language).isEqualTo("ja")
  }

  @Test
  fun aCardThatCouldNotBeReadIsNotMissing() = test { api ->
    val ids = listOf("zz1-7", "zz1-8", "zz1-9")

    scrydex.answer = { answerOf(pageOf(card("zz1-7"), unreadable = listOf("zz1-8"))) }
    assertThat(api.getCards(Game.Pokemon, "en", ids).getOrThrow().missing).containsExactly("zz1-9")

    // It can be either of the two
    scrydex.answer = { answerOf(pageOf(card("zz1-7"), unreadable = listOf(null))) }
    assertThat(api.getCards(Game.Pokemon, "en", ids).getOrThrow().missing).isEmpty()
  }

  private fun test(block: suspend TestScope.(CatalogApi) -> Unit) = runTest {
    block(directCatalogApi(scrydex, ledger, fatherTime = fatherTime))
  }

  private fun assertSent(vararg requests: String, credits: Int) {
    assertThat(scrydex.sent).isEqualTo(requests.toList())
    assertThat(ledger.spent, "credits").isEqualTo(credits)
    assertThat(ledger.reserved, "still reserved").isEqualTo(0)
  }

  private fun CardDto.gradedPrices() = variants.single().gradedPrices
}

internal fun Assert<Result<*>>.failed(): Assert<Throwable> = transform { it.exceptionOrNull() }.isNotNull()
