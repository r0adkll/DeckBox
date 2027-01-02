package app.deckbox.network.demo

import app.deckbox.backend.contract.CardAttributesDto
import app.deckbox.backend.contract.CardDto
import app.deckbox.backend.contract.search.CardQuery
import app.deckbox.backend.contract.search.Clause
import app.deckbox.backend.contract.search.PokemonFieldIds
import app.deckbox.backend.contract.search.Sort
import app.deckbox.backend.contract.search.TextMatch
import app.deckbox.common.test.time.FakeFatherTime
import app.deckbox.core.games.Game
import app.deckbox.core.time.nowInstant
import assertk.all
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.containsExactlyInAnyOrder
import assertk.assertions.containsOnly
import assertk.assertions.each
import assertk.assertions.hasSize
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isIn
import assertk.assertions.isInstanceOf
import assertk.assertions.isNotEmpty
import assertk.assertions.isNotNull
import assertk.assertions.isNull
import assertk.assertions.isTrue
import kotlin.test.Test
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlinx.coroutines.test.runTest

class DemoCatalogApiTest {

  private val time = FakeFatherTime()
  private val api = DemoCatalogApi(time)

  @Test
  fun `every language of the config has expansions`() = runTest {
    val game = api.getConfig().getOrThrow().games.single()

    assertThat(game.languages).containsExactly("en", "ja")
    assertThat(api.getExpansions(Game.Pokemon, "en").getOrThrow().map { it.id }).containsExactly("sv3", "sve", "base1")
    assertThat(api.getExpansions(Game.Pokemon, "ja").getOrThrow().map { it.id }).containsExactly("sv3_ja")
  }

  @Test
  fun `what is not there is a failure`() = runTest {
    val failures = listOf(
      api.getExpansions(Game.Lorcana, "en"),
      api.getExpansions(Game.Pokemon, "fr"),
      api.getExpansion(Game.Pokemon, "ja", "sv3"),
      api.getExpansionCards(Game.Pokemon, "en", "nope", page = 1),
      api.getExpansionCards(Game.Pokemon, "en", "sv3", page = 0),
      api.getExpansionPrices(Game.Pokemon, "en", "nope"),
      api.getCard(Game.Pokemon, "en", "sv3_ja-66"),
      api.getCards(Game.Pokemon, "en", List(101) { "sve-$it" }),
    )

    assertThat(failures.map { it.exceptionOrNull() }).each { it.isNotNull().isInstanceOf<DemoCatalogException>() }
  }

  @Test
  fun `the pages of an expansion have each of its cards once`() = runTest {
    val small = DemoCatalogApi(time, pageSize = 10)
    val pages = (1..3).map { small.getExpansionCards(Game.Pokemon, "en", "sve", it).getOrThrow() }

    assertThat(pages.flatMap { page -> page.items.map { it.id } }).isEqualTo((1..24).map { "sve-$it" })
    assertThat(pages.map { it.count }).containsExactly(10, 10, 4)
    assertThat(pages.map { it.totalCount }).containsOnly(24)
    assertThat(pages.map { it.nextPage }).containsExactly(2, 3, null)
  }

  @Test
  fun `a page that ends with the last card is the last and one after it is empty`() = runTest {
    val small = DemoCatalogApi(time, pageSize = 12)

    assertThat(small.getExpansionCards(Game.Pokemon, "en", "sve", page = 2).getOrThrow().nextPage).isNull()
    val beyond = small.getExpansionCards(Game.Pokemon, "en", "sve", page = 3).getOrThrow()
    assertThat(beyond.items).isEmpty()
    assertThat(beyond.nextPage).isNull()
    assertThat(beyond.totalCount).isEqualTo(24)
  }

  @Test
  fun `a batch lists the ids it does not know`() = runTest {
    val batch = api.getCards(Game.Pokemon, "en", listOf("base1-4", "nope-1", "sve-1", "sv3_ja-66")).getOrThrow()

    assertThat(batch.items.map { it.id }).containsExactly("base1-4", "sve-1")
    assertThat(batch.missing).containsExactly("nope-1", "sv3_ja-66")
  }

  @Test
  fun `whole cards have raw prices and only a single card has graded ones`() = runTest {
    val listed = api.getExpansionCards(Game.Pokemon, "en", "base1", page = 1).getOrThrow().items
    val single = api.getCard(Game.Pokemon, "en", "base1-4").getOrThrow()

    assertThat(listed.flatMap { it.variants }).each { variant ->
      variant.transform { it.rawPrices }.isNotNull()
      variant.transform { it.gradedPrices }.isNull()
    }
    assertThat(single.variants).each { it.transform { variant -> variant.gradedPrices }.isNotNull().isNotEmpty() }
  }

  @Test
  fun `some cards have fresh prices and some stale ones`() = runTest {
    val now = time.nowInstant()
    val variants = api.getExpansionCards(Game.Pokemon, "en", "sv3", page = 1).getOrThrow().items.flatMap { it.variants }

    assertThat(variants.map { now - it.pricesFetchedAt!! }.toSet()).containsExactlyInAnyOrder(2.hours, 3.days)
    assertThat(variants).each { variant ->
      variant.transform { it.nextPriceRefreshNotBefore!! - it.pricesFetchedAt!! }.isEqualTo(24.hours)
    }
  }

  @Test
  fun `prices alone are new and name the unknown ids`() = runTest {
    // Its prices are stale when it is fetched as a card
    val prices = api.getPrices(Game.Pokemon, "en", listOf("sv3-66", "nope-1")).getOrThrow()

    assertThat(prices.cards.keys.toList()).containsExactly("sv3-66")
    assertThat(prices.missing).containsExactly("nope-1")
    val holofoil = prices.cards.getValue("sv3-66").getValue("holofoil")
    assertThat(holofoil.pricesFetchedAt).isEqualTo(time.nowInstant())
    assertThat(holofoil.rawPrices).isNotNull().isNotEmpty()
  }

  @Test
  fun `the prices of an expansion have every variant of its cards`() = runTest {
    val cards = api.getExpansionCards(Game.Pokemon, "ja", "sv3_ja", page = 1).getOrThrow().items
    val prices = api.getExpansionPrices(Game.Pokemon, "ja", "sv3_ja").getOrThrow()

    assertThat(prices.cards.mapValues { (_, variants) -> variants.keys.toList() })
      .isEqualTo(cards.associate { card -> card.id to card.variants.map { it.name } })
    val currencies = prices.cards.mapValues { (_, variants) ->
      variants.values.flatMap { it.rawPrices.orEmpty() }.map { it.currency }.toSet()
    }
    assertThat(currencies.filterValues { "USD" in it }.keys).isEqualTo(setOf("sv3_ja-31", "sv3_ja-66", "sv3_ja-89"))
    assertThat(currencies.values.flatten()).each { it.isIn("JPY", "USD") }
  }

  @Test
  fun `some Japanese cards have dollar rows after the yen rows`() = runTest {
    val variants = api.getCard(Game.Pokemon, "ja", "sv3_ja-66").getOrThrow().variants

    assertThat(variants).each { variant ->
      variant.transform { it.rawPrices.orEmpty().map { row -> row.condition to row.currency } }.containsExactly(
        "NM" to "JPY",
        "LP" to "JPY",
        "DM" to "JPY",
        "NM" to "USD",
        "LP" to "USD",
        "DM" to "USD",
      )
    }
    val nearMint = variants.first().rawPrices.orEmpty().filter { it.condition == "NM" }
    assertThat(nearMint.map { it.market }).containsExactly(900.0, 7.4)
  }

  @Test
  fun `other Japanese cards have yen only`() = runTest {
    val card = api.getCard(Game.Pokemon, "ja", "sv3_ja-11").getOrThrow()

    assertThat(card.variants.flatMap { it.rawPrices.orEmpty() }.map { it.currency }).containsOnly("JPY")
  }

  @Test
  fun `a card that nobody sells has an empty price list`() = runTest {
    val card = api.getCard(Game.Pokemon, "en", "sve-24").getOrThrow()

    assertThat(card.variants.single()).all {
      transform { it.rawPrices }.isNotNull().isEmpty()
      transform { it.gradedPrices }.isNotNull().isEmpty()
      transform { it.pricesFetchedAt }.isNotNull()
    }
  }

  @Test
  fun `some cards have a variant that nobody sells beside one that has prices`() = runTest {
    val variants = api.getCard(Game.Pokemon, "en", "sv3-80").getOrThrow().variants

    assertThat(variants.map { it.rawPrices?.isEmpty() }).containsExactly(false, true)
  }

  @Test
  fun `the basic Energy that deck tips suggest is there`() = runTest {
    val ids = (1..8).map { "sve-$it" }

    val cards = api.getCards(Game.Pokemon, "en", ids).getOrThrow()

    assertThat(cards.missing).isEmpty()
    assertThat(cards.items.map { it.name.removePrefix("Basic ").removeSuffix(" Energy") }).containsExactly(
      "Grass",
      "Fire",
      "Water",
      "Lightning",
      "Psychic",
      "Fighting",
      "Darkness",
      "Metal",
    )
  }

  @Test
  fun `ids are unique and lists of values as printed line up with the canonical ones`() = runTest {
    val cards = allCards("en") + allCards("ja")

    assertThat(cards.map { it.id }.distinct()).hasSize(cards.size)
    assertThat(cards.filter { it.canonicalIncomplete }.map { it.nameEn }).containsExactly(null)
    cards.filter { it.language == "ja" }.forEach { card ->
      val attributes = card.attributes as CardAttributesDto.Pokemon
      val native = attributes.native
      assertThat(native, card.id).isNotNull()
      val printed = native!!.subtypes + native.types + native.evolvesFrom + native.attackCosts.flatten() +
        native.weaknessTypes + native.resistanceTypes + native.retreatCost + native.supertype + native.rarity
      assertThat(printed.any { it.isNullOrEmpty() }, card.id).isFalse()
    }
  }

  @Test
  fun `a card without an English text has no translation`() = runTest {
    val cards = allCards("ja").associate { it.id to (it.attributes as CardAttributesDto.Pokemon).translation }

    assertThat(cards.getValue("sv3_ja-31")).isNull()
    assertThat(cards.getValue("sv3_ja-66")).isNotNull()
  }

  @Test
  fun `a name is found in either language`() = runTest {
    suspend fun find(text: String, mode: TextMatch.Mode) =
      search("ja", CardQuery(text = TextMatch(text, mode)))

    assertThat(find("リザードン", TextMatch.Mode.Prefix)).containsExactly("sv3_ja-66")
    assertThat(find("CHARIZARD", TextMatch.Mode.Contains)).containsExactly("sv3_ja-66")
    assertThat(find("charmander", TextMatch.Mode.Exact)).containsExactly("sv3_ja-11")
    assertThat(find("charm", TextMatch.Mode.Exact)).isEmpty()
  }

  @Test
  fun `a card must match every clause`() = runTest {
    val query = CardQuery(
      clauses = listOf(
        Clause.AnyOf(PokemonFieldIds.TYPES, listOf("Fire", "Water")),
        Clause.Range(PokemonFieldIds.HP, min = 100.0),
        Clause.Not(Clause.Equals(PokemonFieldIds.EXPANSION, "sv3")),
        Clause.Contains(PokemonFieldIds.EVOLVES_FROM, "CHAR"),
      ),
    )

    assertThat(search("en", query)).containsExactly("base1-4")
  }

  @Test
  fun `a card without the number is in no range and not in one is every other card`() = runTest {
    val range = Clause.Range(PokemonFieldIds.HP, min = 0.0)

    val inRange = search("en", CardQuery(clauses = listOf(range)))
    val others = search("en", CardQuery(clauses = listOf(Clause.Not(range))))

    assertThat(inRange.contains("sve-1")).isFalse()
    assertThat(others.contains("sve-1")).isTrue()
    assertThat((inRange + others)).hasSize(allCards("en").size)
  }

  @Test
  fun `damage and cost are of any one attack`() = runTest {
    val strong = CardQuery(clauses = listOf(Clause.Range(PokemonFieldIds.ATTACK_DAMAGE, min = 180.0)))
    val free = CardQuery(clauses = listOf(Clause.Range(PokemonFieldIds.ATTACK_COST, max = 0.0)))

    // `180+` counts as 180
    assertThat(search("en", strong)).containsExactly("sv3-125", "sv3-223")
    assertThat(search("en", free)).containsExactly("sv3-80")
  }

  @Test
  fun `results are sorted with cards that lack the value last in both directions`() = runTest {
    suspend fun sorted(sort: Sort, descending: Boolean? = null) =
      search("en", CardQuery(sort = sort, descending = descending))

    assertThat(sorted(Sort.Release).first()).isEqualTo("sv3-1")
    assertThat(sorted(Sort.Release, descending = false).first()).isEqualTo("base1-1")
    assertThat(sorted(Sort.Name).first()).isEqualTo("base1-43")
    assertThat(sorted(Sort.Number, descending = true).first()).isEqualTo("sv3-225")
    assertThat(sorted(Sort.Price).first()).isEqualTo("base1-4")
    assertThat(sorted(Sort.Price).last()).isEqualTo("sve-24")
    assertThat(sorted(Sort.Price, descending = false).last()).isEqualTo("sve-24")
  }

  @Test
  fun `a search is paged`() = runTest {
    val small = DemoCatalogApi(time, pageSize = 50)
    val pages = (1..2).map { small.searchCards(Game.Pokemon, "en", CardQuery(page = it)).getOrThrow() }

    assertThat(pages.flatMap { page -> page.items.map { it.id } }).isEqualTo(search("en", CardQuery()))
    assertThat(pages.map { it.nextPage }).containsExactly(2, null)
  }

  @Test
  fun `a query that the schema does not allow is a failure`() = runTest {
    val clauses = listOf(
      Clause.Equals("nope", "x"),
      Clause.Contains(PokemonFieldIds.TYPES, "Fire"),
      Clause.Not(Clause.Range(PokemonFieldIds.RARITY, min = 1.0)),
      Clause.Contains(PokemonFieldIds.EVOLVES_FROM, " "),
    )

    clauses.forEach { clause ->
      val result = api.searchCards(Game.Pokemon, "en", CardQuery(clauses = listOf(clause)))
      assertThat(result.exceptionOrNull(), "$clause").isNotNull().isInstanceOf<DemoCatalogException>()
    }
  }

  private suspend fun search(language: String, query: CardQuery): List<String> =
    api.searchCards(Game.Pokemon, language, query).getOrThrow().items.map { it.id }

  private suspend fun allCards(language: String): List<CardDto> =
    api.searchCards(Game.Pokemon, language, CardQuery()).getOrThrow().also { assertThat(it.nextPage).isNull() }.items
}
