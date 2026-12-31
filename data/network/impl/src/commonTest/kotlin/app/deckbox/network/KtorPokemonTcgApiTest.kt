package app.deckbox.network

import app.deckbox.core.model.Card
import app.deckbox.core.model.Expansion
import app.deckbox.core.model.Legalities
import app.deckbox.core.model.Legality
import app.deckbox.core.model.SuperType
import app.deckbox.core.model.Type
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isBetween
import assertk.assertions.isEqualTo
import assertk.assertions.isFailure
import assertk.assertions.isFalse
import assertk.assertions.isInstanceOf
import assertk.assertions.isNotNull
import assertk.assertions.isNull
import assertk.assertions.isTrue
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.cache.HttpCache
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.HttpRequestData
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import kotlin.test.Test
import kotlin.time.Clock
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZoneContext
import kotlinx.datetime.toLocalDateTime
import kotlinx.serialization.json.Json

/**
 * Drives the real [KtorPokemonTcgApi] against a [MockEngine].
 *
 * Tests named `currentBehavior_*` pin behaviour that is known to be wrong, so that a library upgrade cannot
 * change it unnoticed. They are not a specification: update them when the behaviour is fixed.
 */
class KtorPokemonTcgApiTest {

  private val requests = mutableListOf<HttpRequestData>()

  //region Requests

  @Test
  fun getCards_sendsFiltersAsQueryParameters() = runTest {
    val filters = mapOf("q" to "name:\"charizard ex\" set.id:sv3", "page" to "2", "pageSize" to "2")

    val _ = api(Fixtures.CARDS).getCards(filters).getOrThrow()

    val request = requests.single()
    assertThat(request.method).isEqualTo(HttpMethod.Get)
    assertThat(request.urlWithoutQuery()).isEqualTo("https://api.pokemontcg.io/v2/cards")
    assertThat(request.queryParameters()).isEqualTo(filters.mapValues { listOf(it.value) })
  }

  @Test
  fun getCards_withoutFilters_sendsNoQuery() = runTest {
    val _ = api(Fixtures.CARDS).getCards().getOrThrow()

    assertThat(requests.single().url.toString()).isEqualTo("https://api.pokemontcg.io/v2/cards")
  }

  @Test
  fun getExpansions_requestsAllSets() = runTest {
    val _ = api(Fixtures.SETS).getExpansions().getOrThrow()

    val request = requests.single()
    assertThat(request.method).isEqualTo(HttpMethod.Get)
    assertThat(request.url.toString()).isEqualTo("https://api.pokemontcg.io/v2/sets")
  }

  @Test
  fun everyRequestCarriesTheApiKeyHeader() = runTest {
    val _ = api(Fixtures.CARDS).getCards().getOrThrow()
    val _ = api(Fixtures.SETS).getExpansions().getOrThrow()

    assertThat(requests.map { it.headers.getAll("X-Api-Key") })
      .containsExactly(listOf(API_KEY), listOf(API_KEY))
  }

  @Test
  fun blankApiKeyIsStillSentAsAnEmptyHeader() = runTest {
    val _ = api(Fixtures.CARDS, apiKey = "").getCards().getOrThrow()

    assertThat(requests.single().headers.getAll("X-Api-Key")).isEqualTo(listOf(""))
  }

  //endregion

  //region Responses

  @Test
  fun getCards_mapsPaging() = runTest {
    val response = api(Fixtures.CARDS).getCards().getOrThrow()

    assertThat(response.data.map { it.id }).containsExactly("sv3-125", "base1-94")
    assertThat(response.page).isEqualTo(2)
    assertThat(response.pageSize).isEqualTo(2)
    assertThat(response.count).isEqualTo(2)
    assertThat(response.totalCount).isEqualTo(7)
    assertThat(response.hasMore).isTrue()
  }

  @Test
  fun getCards_mapsACompleteCard() = runTest {
    val card = api(Fixtures.CARDS).getCards().getOrThrow().data.first()

    // The TCGPlayer date is the current date, see currentBehavior_tcgPlayerUpdatedAtIsIgnored
    val tcgPlayerUpdatedAt = assertNotNullAndGet(card.tcgPlayer).updatedAt
    assertThat(card).isEqualTo(charizardEx(tcgPlayerUpdatedAt))
  }

  @Test
  fun getCards_mapsASparseCard() = runTest {
    val card = api(Fixtures.CARDS).getCards().getOrThrow().data.last()

    assertThat(card.supertype).isEqualTo(SuperType.TRAINER)
    assertThat(card.subtypes).isEqualTo(emptyList())
    assertThat(card.hp).isNull()
    assertThat(card.types).isNull()
    assertThat(card.attacks).isNull()
    assertThat(card.expansion).isEqualTo(base)
    assertThat(card.legalities).isEqualTo(Legalities(unlimited = Legality.LEGAL))
    assertThat(card.cardMarket).isNull()
    assertThat(assertNotNullAndGet(card.tcgPlayer).prices).isEqualTo(
      Card.TcgPlayer.Prices(
        normal = Card.TcgPlayer.Price(low = 0.1, mid = 0.35, high = 5.0, market = 0.3, directLow = null),
        holofoil = null,
        reverseHolofoil = null,
        firstEditionHolofoil = null,
        firstEditionNormal = Card.TcgPlayer.Price(market = 1.25),
      ),
    )
  }

  @Test
  fun getExpansions_mapsExpansions() = runTest {
    val expansions = api(Fixtures.SETS).getExpansions().getOrThrow()

    assertThat(expansions).containsExactly(obsidianFlames, base)
  }

  @Test
  fun errorStatusIsAnApiExceptionFailure() = runTest {
    val api = api("""{ "error": { "message": "Rate limited", "code": 429 } }""", HttpStatusCode.TooManyRequests)

    assertThat(api.getCards()).isFailure().isInstanceOf<ApiException>()
    assertThat(api.getExpansions()).isFailure().isInstanceOf<ApiException>()
  }

  @Test
  fun malformedBodyIsAFailure() = runTest {
    val api = api("""{ "data": [{}] }""")

    assertThat(api.getCards()).isFailure()
    assertThat(api.getExpansions()).isFailure()
    assertThat(api.getRarities()).isFailure()
    assertThat(api.getSubtypes()).isFailure()
  }

  //endregion

  //region Tolerating incomplete live data

  @Test
  fun getExpansions_malformedUpdatedAtFallsBackToTheReleaseDate() = runTest {
    val expansion = api(Fixtures.sets(Fixtures.LIVE_SET_MALFORMED_UPDATED_AT)).getExpansions().getOrThrow().single()

    assertThat(expansion.updatedAt).isEqualTo(LocalDateTime(2026, 3, 27, 0, 0))
  }

  @Test
  fun getExpansions_missingUpdatedAtFallsBackToTheReleaseDate() = runTest {
    val set = Fixtures.LIVE_SET_NO_PRINTED_TOTAL.replace("\"updatedAt\": \"2026/09/14 15:00:00\",", "")

    val expansion = api(Fixtures.sets(set)).getExpansions().getOrThrow().single()

    assertThat(expansion.updatedAt).isEqualTo(LocalDateTime(2026, 9, 16, 0, 0))
  }

  @Test
  fun getExpansions_missingPrintedTotalFallsBackToTotal() = runTest {
    val expansion = api(Fixtures.sets(Fixtures.LIVE_SET_NO_PRINTED_TOTAL)).getExpansions().getOrThrow().single()

    assertThat(expansion.printedTotal).isEqualTo(30)
  }

  @Test
  fun getCards_acceptsASetWithoutLegalitiesOrUpdatedAt() = runTest {
    val card = api(Fixtures.cards(Fixtures.LIVE_CARD_SPARSE_SET)).getCards().getOrThrow().data.single()

    assertThat(card.expansion.legalities).isNull()
    assertThat(card.expansion.updatedAt).isEqualTo(LocalDateTime(2026, 11, 6, 0, 0))
    assertThat(card.legalities).isEqualTo(Legalities(Legality.LEGAL, Legality.LEGAL, Legality.LEGAL))
  }

  @Test
  fun getCards_acceptsACardWithoutLegalities() = runTest {
    val body = Fixtures.cards(Fixtures.LIVE_CARD_SPARSE_SET.replace("\"legalities\":", "\"ignored\":"))

    assertThat(api(body).getCards().getOrThrow().data.single().legalities).isNull()
  }

  @Test
  fun getCards_malformedCardMarketDateFallsBackToToday() = runTest {
    val body = Fixtures.CARDS.replace("2023/09/02", "2023/009/02")

    val before = today()
    val card = api(body).getCards().getOrThrow().data.first()

    assertThat(assertNotNullAndGet(card.cardMarket).updatedAt).isBetween(before, today())
  }

  @Test
  fun getExpansions_skipsItemsThatCannotBeRead() = runTest {
    val undecodable = """{ "id": "broken" }"""
    val unmappable = Fixtures.LIVE_SET_NO_PRINTED_TOTAL.replace("2026/09/16", "soon")
    val body = Fixtures.sets(undecodable, unmappable, Fixtures.LIVE_SET_MALFORMED_UPDATED_AT)

    val expansions = api(body).getExpansions().getOrThrow()

    assertThat(expansions.map { it.id }).containsExactly("me3")
  }

  @Test
  fun getCards_skipsItemsThatCannotBeRead() = runTest {
    val body = Fixtures.cards("""{ "id": "broken" }""", "null", Fixtures.LIVE_CARD_SPARSE_SET)

    val response = api(body).getCards().getOrThrow()

    assertThat(response.data.map { it.id }).containsExactly("me6-1")
    assertThat(response.count).isEqualTo(1)
    assertThat(response.hasMore).isFalse()
  }

  //endregion

  //region Known bugs, pinned

  /** The API wraps the card in `data`, but the client decodes the body as the card itself. */
  @Test
  fun currentBehavior_getCard_failsOnTheRealEnvelopeAndOnlyReadsABareCard() = runTest {
    assertThat(api(Fixtures.CARD_ENVELOPE).getCard("sv3-125")).isFailure()

    val card = api(Fixtures.CARD_BARE).getCard("sv3-125").getOrThrow()
    assertThat(card).isEqualTo(charizardEx(assertNotNullAndGet(card.tcgPlayer).updatedAt))

    assertThat(requests.map { it.url.toString() }.distinct())
      .containsExactly("https://api.pokemontcg.io/v2/cards/sv3-125")
  }

  /** The API wraps the set in `data`, but the client decodes the body as the set itself. */
  @Test
  fun currentBehavior_getExpansion_failsOnTheRealEnvelopeAndOnlyReadsABareSet() = runTest {
    assertThat(api(Fixtures.SET_ENVELOPE).getExpansion("sv3")).isFailure()

    assertThat(api(Fixtures.SET_BARE).getExpansion("sv3").getOrThrow()).isEqualTo(obsidianFlames)

    assertThat(requests.map { it.url.toString() }.distinct())
      .containsExactly("https://api.pokemontcg.io/v2/sets/sv3")
  }

  /**
   * The client builds a `q` filter from the codes but discards it (it calls the top-level `parameters { }`
   * builder, not the URL's own parameters), so every set is requested and returned.
   */
  @Test
  fun currentBehavior_getExpansionsByCode_dropsTheFilter() = runTest {
    val expansions = api(Fixtures.SETS).getExpansions(setOf("OBF")).getOrThrow()

    assertThat(requests.single().url.toString()).isEqualTo("https://api.pokemontcg.io/v2/sets")
    assertThat(expansions).containsExactly(obsidianFlames, base)
  }

  /** The API sends `tcgplayer.updatedAt`, the client reads `updated` and falls back to today. */
  @Test
  fun currentBehavior_tcgPlayerUpdatedAtIsIgnored() = runTest {
    val before = today()
    val card = api(Fixtures.CARDS).getCards().getOrThrow().data.first()
    val after = today()

    assertThat(assertNotNullAndGet(card.tcgPlayer).updatedAt).isBetween(before, after)
  }

  //endregion

  private fun api(
    body: String,
    status: HttpStatusCode = HttpStatusCode.OK,
    apiKey: String = API_KEY,
  ): PokemonTcgApi {
    val engine = MockEngine { request ->
      requests += request
      respond(body, status, headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()))
    }
    return KtorPokemonTcgApi(httpClient(engine), apiKey)
  }

  /**
   * Mirrors [HttpClientModule.provideHttpClient], which picks its own engine and so cannot take a mock one.
   * The logging plugin is left out.
   */
  private fun httpClient(engine: MockEngine) = HttpClient(engine) {
    install(ContentNegotiation) {
      json(
        Json {
          isLenient = true
          ignoreUnknownKeys = true
        },
      )
    }
    install(HttpCache)
  }

  private fun HttpRequestData.urlWithoutQuery(): String = url.toString().substringBefore('?')

  private fun HttpRequestData.queryParameters(): Map<String, List<String>> =
    url.parameters.entries().associate { it.key to it.value }

  private fun today(): LocalDate = Clock.System.now().toLocalDateTime(TimeZoneContext.System.currentTimeZone()).date

  private fun <T : Any> assertNotNullAndGet(value: T?): T {
    assertThat(value).isNotNull()
    return value!!
  }
}

private const val API_KEY = "test-api-key"

private val obsidianFlames = Expansion(
  id = "sv3",
  name = "Obsidian Flames",
  series = "Scarlet & Violet",
  printedTotal = 197,
  total = 230,
  legalities = Legalities(Legality.LEGAL, Legality.LEGAL, Legality.LEGAL),
  ptcgoCode = "OBF",
  releaseDate = LocalDate(2023, 8, 11),
  updatedAt = LocalDateTime(2023, 8, 11, 15, 0, 0),
  images = Expansion.Images(
    symbol = "https://images.pokemontcg.io/sv3/symbol.png",
    logo = "https://images.pokemontcg.io/sv3/logo.png",
  ),
)

private val base = Expansion(
  id = "base1",
  name = "Base",
  series = "Base",
  printedTotal = 102,
  total = 102,
  legalities = Legalities(unlimited = Legality.LEGAL),
  ptcgoCode = null,
  releaseDate = LocalDate(1999, 1, 9),
  updatedAt = LocalDateTime(2022, 10, 10, 15, 12, 0),
  images = Expansion.Images(
    symbol = "https://images.pokemontcg.io/base1/symbol.png",
    logo = "https://images.pokemontcg.io/base1/logo.png",
  ),
)

private fun charizardEx(tcgPlayerUpdatedAt: LocalDate) = Card(
  id = "sv3-125",
  name = "Charizard ex",
  image = Card.Image(
    small = "https://images.pokemontcg.io/sv3/125.png",
    large = "https://images.pokemontcg.io/sv3/125_hires.png",
  ),
  supertype = SuperType.POKEMON,
  subtypes = listOf("Stage 2", "Tera", "ex"),
  level = null,
  hp = 330,
  types = listOf(Type.DARKNESS),
  evolvesFrom = "Charmeleon",
  evolvesTo = null,
  rules = listOf("When your Pokémon ex is Knocked Out, your opponent takes 2 Prize cards."),
  ancientTrait = null,
  abilities = listOf(
    Card.Ability(
      name = "Infernal Reign",
      text = "Search your deck for up to 3 Basic Fire Energy.",
      type = "Ability",
    ),
  ),
  attacks = listOf(
    Card.Attack(
      cost = listOf(Type.FIRE, Type.FIRE),
      name = "Burning Darkness",
      text = "This attack does 30 more damage for each Prize card your opponent has taken.",
      damage = "180+",
      convertedEnergyCost = 2,
    ),
  ),
  weaknesses = listOf(Card.Effect(Type.GRASS, "×2")),
  resistances = null,
  retreatCost = listOf(Type.COLORLESS, Type.COLORLESS),
  convertedRetreatCost = 2,
  number = "125",
  expansion = obsidianFlames,
  artist = "5ban Graphics",
  rarity = "Double Rare",
  flavorText = null,
  nationalPokedexNumbers = listOf(6),
  legalities = Legalities(Legality.LEGAL, Legality.LEGAL, Legality.LEGAL),
  tcgPlayer = Card.TcgPlayer(
    url = "https://prices.pokemontcg.io/tcgplayer/sv3-125",
    updatedAt = tcgPlayerUpdatedAt,
    prices = Card.TcgPlayer.Prices(
      normal = null,
      holofoil = Card.TcgPlayer.Price(low = 10.5, mid = 14.25, high = 99.99, market = 13.4, directLow = 12.75),
      reverseHolofoil = null,
      firstEditionHolofoil = null,
      firstEditionNormal = null,
    ),
  ),
  cardMarket = Card.CardMarket(
    url = "https://prices.pokemontcg.io/cardmarket/sv3-125",
    updatedAt = LocalDate(2023, 9, 2),
    prices = Card.CardMarket.Prices(
      averageSellPrice = 11.1,
      lowPrice = 7.5,
      trendPrice = 11.8,
      germanProLow = 0.0,
      suggestedPrice = 0.0,
      reverseHoloSell = 0.0,
      reverseHoloLow = 0.0,
      reverseHoloTrend = 0.0,
      lowPriceExPlus = 8.0,
      avg1 = 11.3,
      avg7 = 11.6,
      avg30 = 13.2,
      reverseHoloAvg1 = 0.0,
      reverseHoloAvg7 = 0.0,
      reverseHoloAvg30 = 0.0,
    ),
  ),
)
