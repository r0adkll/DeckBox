package app.deckbox.decks.impl.user

import app.deckbox.backend.contract.CardAttributesDto
import app.deckbox.backend.contract.CardDto
import app.deckbox.backend.contract.RawPriceDto
import app.deckbox.backend.contract.VariantDto
import app.deckbox.common.test.db.TestDatabases
import app.deckbox.common.test.db.testDatabases
import app.deckbox.common.test.time.FakeFatherTime
import app.deckbox.core.cards.Card
import app.deckbox.core.cards.Stacked
import app.deckbox.core.cards.stack
import app.deckbox.core.catalog.CatalogMode
import app.deckbox.core.decks.DeckContents
import app.deckbox.core.games.Game
import app.deckbox.core.time.nowInstant
import app.deckbox.db.mapping.toCard
import app.deckbox.db.mapping.toCatalogCards
import app.deckbox.features.cards.impl.catalog.StoreCatalogCardRepository
import app.deckbox.features.decks.api.user.UserDeckRepository
import app.deckbox.games.api.GameDefinition
import app.deckbox.games.api.GameDefinitions
import app.deckbox.games.api.Rule
import app.deckbox.games.api.Validation
import app.deckbox.games.pokemon.impl.PokemonGameDefinition
import app.deckbox.network.test.CatalogFixtures
import app.deckbox.network.test.FakeCatalogApi
import assertk.assertThat
import assertk.assertions.isEmpty
import kotlin.time.Duration
import kotlin.time.Instant
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

/** Decks over both real databases and the real catalog repository, whose API fails every call. */
abstract class UserDeckTestCase {

  protected val api = FakeCatalogApi()
  protected val time = FakeFatherTime()
  protected val now: Instant get() = time.nowInstant()
  protected val rules = CountingRules()

  protected val charmander = cardDto("sv3-26", "Charmander", "Pokémon", "Basic", types = listOf("Fire"))
  protected val switch = cardDto("sv1-194", "Switch", "Trainer", "Item")
  protected val fireEnergy = cardDto("sve-2", "Basic Fire Energy", "Energy", "Basic")

  /** 60 cards that meet every rule. */
  protected val legalDeck: List<Stacked<Card>> = listOf(
    charmander.toCard().stack(4),
    switch.toCard().stack(4),
    fireEnergy.toCard().stack(52),
  )

  /** Runs [block], and then checks that it made no request. */
  protected fun deckTest(block: suspend TestScope.(UserDeckRepository, TestDatabases) -> Unit) =
    testDatabases { databases ->
      block(repository(databases), databases)
      assertThat(api.calls).isEmpty()
    }

  /** A repository with nothing in memory yet, as after a restart. */
  protected fun TestScope.repository(
    databases: TestDatabases,
    definitions: Map<Game, GameDefinition> = mapOf(Game.Pokemon to rules),
    mode: CatalogMode = CatalogMode.Backend,
  ): UserDeckRepository = DatabaseUserDeckRepository(
    reader = databases.userReader,
    writer = databases.userWriter,
    catalog = StoreCatalogCardRepository(api, databases.catalog, mode, time, backgroundScope),
    checks = DeckChecks(GameDefinitions(definitions)),
    fatherTime = time,
  )

  protected suspend fun TestDatabases.saveToCatalog(vararg cards: CardDto) =
    catalog.saveCards(cards.toList().toCatalogCards(now))

  protected suspend fun UserDeckRepository.counts(deckId: String, board: String = "main"): List<Pair<String, Int>> =
    observeContents(deckId).first()?.cards?.get(board).orEmpty().map { it.card.name to it.count }

  protected fun pass(duration: Duration) {
    time.now = (now + duration).toLocalDateTime(TimeZone.UTC)
  }
}

/** Pokémon's rules, and how often a deck was checked by them. */
class CountingRules : GameDefinition by PokemonGameDefinition {
  var checks = 0
    private set

  override val rules: Set<Rule> = PokemonGameDefinition.rules + object : Rule {
    override val name = "counting"
    override fun check(deck: DeckContents): Validation {
      checks++
      return Validation.Valid
    }
  }
}

internal fun cardDto(
  id: String,
  name: String,
  supertype: String?,
  subtype: String,
  types: List<String> = emptyList(),
  variants: List<VariantDto> = listOf(VariantDto(name = "normal")),
): CardDto {
  val fixture = CatalogFixtures.CardsPage.value.items.first()
  val attributes = fixture.attributes as CardAttributesDto.Pokemon
  return fixture.copy(
    id = id,
    name = name,
    nameEn = name,
    images = fixture.images.map { it.copy(small = "$id-small") },
    expansion = fixture.expansion.copy(id = id.substringBefore('-')),
    variants = variants,
    attributes = attributes.copy(
      supertype = supertype,
      subtypes = listOf(subtype),
      types = types,
      evolvesFrom = emptyList(),
    ),
  )
}

/** This card with one variant, whose near-mint price is [market], or that was fetched and has none. */
internal fun CardDto.priced(market: Double?, at: Instant, currency: String = "USD"): CardDto = copy(
  variants = listOf(
    VariantDto(
      name = "normal",
      rawPrices = listOfNotNull(market?.let { RawPriceDto("NM", low = null, market = it, currency = currency) }),
      pricesFetchedAt = at,
    ),
  ),
)
