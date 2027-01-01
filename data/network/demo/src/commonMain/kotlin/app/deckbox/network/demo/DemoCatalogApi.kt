package app.deckbox.network.demo

import app.deckbox.backend.contract.CardBatchDto
import app.deckbox.backend.contract.CardDto
import app.deckbox.backend.contract.ConfigDto
import app.deckbox.backend.contract.ExpansionDto
import app.deckbox.backend.contract.GameConfigDto
import app.deckbox.backend.contract.PageDto
import app.deckbox.backend.contract.PricesDto
import app.deckbox.backend.contract.search.CardQuery
import app.deckbox.core.games.Game
import app.deckbox.core.time.FatherTime
import app.deckbox.core.time.nowInstant
import app.deckbox.network.catalog.CatalogApi
import kotlin.time.Instant
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

/**
 * Demo data: a small made-up catalog in memory, for development builds until there is a Scrydex key (#440). It answers
 * as the backend would, in English and Japanese Pokémon. It says nothing about Scrydex's own search, ids or variant
 * names.
 *
 * Prices are dated from the time of the call. In a response with whole cards some are 3 days old, and in one with only
 * prices all are new, so refreshing the prices of a card has a visible effect. A card keeps its new prices until the app
 * restarts, so that a list fetched later does not bring the old ones back.
 */
class DemoCatalogApi internal constructor(
  private val fatherTime: FatherTime,
  private val pageSize: Int,
) : CatalogApi {

  constructor(fatherTime: FatherTime) : this(fatherTime, pageSize = MAX_BATCH)

  /** When the prices of a card were last asked for on their own, by its id. */
  private val refreshedAt = MutableStateFlow(emptyMap<String, Instant>())

  override suspend fun getConfig(): Result<ConfigDto> = Result.success(
    ConfigDto(
      games = listOf(
        GameConfigDto(
          game = Game.Pokemon.slug,
          languages = DemoExpansions.map { it.expansion.language }.distinct(),
          hasGradedPrices = true,
          hasPriceTrends = true,
        ),
      ),
    ),
  )

  override suspend fun getExpansions(game: Game, language: String): Result<List<ExpansionDto>> = answer {
    expansions(game, language).map { it.expansion }
  }

  override suspend fun getExpansion(game: Game, language: String, id: String): Result<ExpansionDto> = answer {
    expansion(game, language, id).expansion
  }

  override suspend fun getExpansionCards(
    game: Game,
    language: String,
    expansionId: String,
    page: Int,
  ): Result<PageDto<CardDto>> = answer { expansion(game, language, expansionId).cards.toPage(page) }

  override suspend fun getExpansionPrices(
    game: Game,
    language: String,
    expansionId: String,
  ): Result<PricesDto> = answer { expansion(game, language, expansionId).cards.toPrices() }

  override suspend fun getCard(game: Game, language: String, id: String): Result<CardDto> = answer {
    val card = cards(game, language).find { it.card.id == id } ?: refuse("no card $id in $language")
    card.toDto(withGraded = true)
  }

  override suspend fun getCards(game: Game, language: String, ids: List<String>): Result<CardBatchDto> = answer {
    val (found, missing) = lookUp(game, language, ids)
    CardBatchDto(items = found.map { it.toDto() }, missing = missing)
  }

  override suspend fun searchCards(game: Game, language: String, query: CardQuery): Result<PageDto<CardDto>> = answer {
    query.invalidReason()?.let { refuse(it) }
    val released = expansions(game, language).associate { it.expansion.id to it.expansion.releaseDate }
    cards(game, language)
      .filter { query.matches(it.card) }
      .sortedWith(query.order { released[it.expansion.id] })
      .toPage(query.page)
  }

  override suspend fun getPrices(game: Game, language: String, ids: List<String>): Result<PricesDto> = answer {
    val (found, missing) = lookUp(game, language, ids)
    found.toPrices().copy(missing = missing)
  }

  private fun expansions(game: Game, language: String): List<DemoExpansion> =
    DemoExpansions.filter { it.expansion.game == game.slug && it.expansion.language == language }
      .ifEmpty { refuse("no ${game.slug} cards in $language") }

  private fun expansion(game: Game, language: String, id: String): DemoExpansion =
    expansions(game, language).find { it.expansion.id == id } ?: refuse("no expansion $id in $language")

  private fun cards(game: Game, language: String): List<DemoCard> = expansions(game, language).flatMap { it.cards }

  /** The cards with these [ids] in the order asked, and the ids that no card has. */
  private fun lookUp(game: Game, language: String, ids: List<String>): Pair<List<DemoCard>, List<String>> {
    if (ids.size > MAX_BATCH) refuse("${ids.size} ids are more than $MAX_BATCH")
    val byId = cards(game, language).associateBy { it.card.id }
    val (known, missing) = ids.distinct().partition { it in byId }
    return known.map { byId.getValue(it) } to missing
  }

  private fun List<DemoCard>.toPage(page: Int): PageDto<CardDto> {
    if (page < 1) refuse("pages start at 1, not $page")
    val items = drop((page - 1) * pageSize).take(pageSize).map { it.toDto() }
    return PageDto(
      items = items,
      page = page,
      pageSize = pageSize,
      count = items.size,
      totalCount = size,
      nextPage = (page + 1).takeIf { page * pageSize < size },
    )
  }

  private fun DemoCard.toDto(withGraded: Boolean = false): CardDto =
    toDto(fatherTime.nowInstant(), refreshedAt.value[card.id], withGraded)

  private fun List<DemoCard>.toPrices(): PricesDto {
    val now = fatherTime.nowInstant()
    refreshedAt.update { it + associate { card -> card.card.id to now } }
    return PricesDto(cards = associate { it.card.id to it.newPrices(now) })
  }

  private inline fun <T> answer(block: () -> T): Result<T> = try {
    Result.success(block())
  } catch (e: DemoCatalogException) {
    Result.failure(e)
  }

  private fun refuse(reason: String): Nothing = throw DemoCatalogException(reason)

  private companion object {
    /** The most ids in a batch, and the size of a page. Design 0002, "App-facing API". */
    const val MAX_BATCH = 100
  }
}

/** The demo catalog has no answer, where the backend would send a 400 or a 404. */
class DemoCatalogException(reason: String) : Exception("Demo catalog: $reason")
