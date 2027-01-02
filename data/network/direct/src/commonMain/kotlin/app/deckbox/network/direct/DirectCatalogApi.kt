package app.deckbox.network.direct

import app.deckbox.backend.contract.CardBatchDto
import app.deckbox.backend.contract.CardDto
import app.deckbox.backend.contract.ConfigDto
import app.deckbox.backend.contract.ExpansionDto
import app.deckbox.backend.contract.GameConfigDto
import app.deckbox.backend.contract.PageDto
import app.deckbox.backend.contract.PricesDto
import app.deckbox.backend.contract.VariantPricesDto
import app.deckbox.backend.contract.search.CardQuery
import app.deckbox.backend.scrydex.ScrydexApi
import app.deckbox.backend.scrydex.ScrydexCredits
import app.deckbox.backend.scrydex.ScrydexException
import app.deckbox.backend.scrydex.ScrydexPage
import app.deckbox.backend.scrydex.ScrydexResponse
import app.deckbox.backend.scrydex.dto.ScrydexExpansion
import app.deckbox.backend.scrydex.dto.ScrydexPokemonCard
import app.deckbox.backend.scrydex.mapper.toCardDto
import app.deckbox.backend.scrydex.mapper.toExpansionDto
import app.deckbox.backend.scrydex.query.ScrydexQuery
import app.deckbox.backend.scrydex.query.toScrydexQuery
import app.deckbox.core.catalog.CatalogFreshness
import app.deckbox.core.coroutines.DispatcherProvider
import app.deckbox.core.games.Game
import app.deckbox.core.logging.LogPriority
import app.deckbox.core.logging.bark
import app.deckbox.core.time.FatherTime
import app.deckbox.core.time.nowInstant
import app.deckbox.network.catalog.CatalogApi
import app.deckbox.network.catalog.CatalogRefusedException
import app.deckbox.network.catalog.NoScrydexKeyException
import app.deckbox.network.catalog.RequestRejectedException
import app.deckbox.network.catalog.UnsearchableTextException
import app.deckbox.network.catalog.UnsupportedSearchException
import kotlin.time.Instant
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.updateAndGet
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * The catalog straight from Scrydex, paid for with the user's credits. Design 0002, "Direct mode" has the requests of
 * each call and what they cost.
 *
 * **Every call but [getConfig] can cost credits each time it is made.** Only [getExpansion] answers from memory, if it
 * has the list. So a caller makes one only for data that is not stored, or when the user has seen the cost.
 *
 * Failures are [DailyCreditLimitReachedException], [NoScrydexKeyException], [CatalogRefusedException] for what
 * cannot succeed, and otherwise a [ScrydexException]. One that was paid for is returned again without sending the same
 * request, until the app restarts.
 */
internal class DirectCatalogApi(
  api: ScrydexApi,
  ledger: CreditLedger,
  private val fatherTime: FatherTime,
  private val dispatchers: DispatcherProvider,
) : CatalogApi {

  private val requests = PaidRequests(api, ledger)

  private val expansionLists = Languages.associateWith { ExpansionList(it) }

  /** By language and expansion. One stays only while it has pages of a call that failed. */
  private val expansionPrices = MutableStateFlow(emptyMap<Pair<String, String>, PagedCall<ScrydexPokemonCard>>())

  /** Whether the user's plan has them. Not known before an answer has some. */
  private val hasGradedPrices = MutableStateFlow(false)

  override suspend fun getConfig(): Result<ConfigDto> {
    val pokemon = GameConfigDto(Game.Pokemon.slug, Languages, hasGradedPrices = hasGradedPrices.value)
    return Result.success(ConfigDto(listOf(pokemon)))
  }

  override suspend fun getExpansions(game: Game, language: String): Result<List<ExpansionDto>> =
    call(game, language) { expansionLists.getValue(language).fetch() }

  override suspend fun getExpansion(game: Game, language: String, id: String): Result<ExpansionDto> =
    call(game, language) {
      expansionLists.getValue(language).get().mapCatching { list -> list.find { it.id == id } ?: throw notFound() }
    }

  override suspend fun getExpansionCards(
    game: Game,
    language: String,
    expansionId: String,
    page: Int,
  ): Result<PageDto<CardDto>> = call(game, language) {
    requests.send(ScrydexRequest.ExpansionCards(language, expansionId, page)).map { it.toPageDto() }
  }

  /** The pages of [getExpansionCards] have the same prices, so nobody needs this after those. */
  override suspend fun getExpansionPrices(game: Game, language: String, expansionId: String): Result<PricesDto> =
    call(game, language) {
      val key = language to expansionId
      val pages = expansionPrices.updateAndGet { calls ->
        if (key in calls) {
          calls
        } else {
          calls + (key to PagedCall(requests) { ScrydexRequest.ExpansionCards(language, expansionId, it) })
        }
      }.getValue(key)
      pages.fetch().map { answers ->
        expansionPrices.update { it - key }
        PricesDto(answers.flatMap { it.cards() }.toPrices())
      }
    }

  override suspend fun getCard(game: Game, language: String, id: String): Result<CardDto> = call(game, language) {
    val request = ScrydexRequest.Card(language, id)
    requests.send(request).mapCatching { answer ->
      listOf(answer.value).toDtos(answer.time).find { it.language == language }
        ?: throw notFound(answer.credits).also { requests.remember(request, it) }
    }
  }

  override suspend fun getCards(game: Game, language: String, ids: List<String>): Result<CardBatchDto> =
    call(game, language) { batch(language, ids) }

  override suspend fun searchCards(game: Game, language: String, query: CardQuery): Result<PageDto<CardDto>> =
    call(game, language) {
      when (val rendered = query.toScrydexQuery()) {
        is ScrydexQuery.Refused -> Result.failure(rendered.reason.toException())
        is ScrydexQuery.Ready ->
          requests.send(ScrydexRequest.Search(language, rendered.q, rendered.orderBy, query.page))
            .map { it.toPageDto() }
            .recoverCatching { throw if (it.isBadRequest) UnsupportedSearchException() else it }
      }
    }

  override suspend fun getPrices(game: Game, language: String, ids: List<String>): Result<PricesDto> =
    call(game, language) { batch(language, ids).map { PricesDto(it.items.toPrices(), it.missing) } }

  private suspend fun batch(language: String, ids: List<String>): Result<CardBatchDto> {
    if (ids.isEmpty()) return Result.success(CardBatchDto(emptyList()))
    val request = ScrydexRequest.Cards(ids.toSet())
    if (request.ids.size > CreditCosts.CARDS_PER_PAGE) {
      return Result.failure(ScrydexException.Refused("${request.ids.size} card ids"))
    }
    return requests.send(request).map { answer ->
      val cards = answer.cards().filter { it.language == language }
      val unreadable = answer.value.unreadable
      // Scrydex has those that could not be read. Without the id of one, any card can be it.
      val known = cards.map { it.id } + unreadable
      CardBatchDto(cards, missing = if (null in unreadable) emptyList() else request.ids.filter { it !in known })
    }
  }

  /** Off the main thread: the key may have to be read, and an answer is large. */
  private suspend fun <T> call(game: Game, language: String, block: suspend () -> Result<T>): Result<T> {
    if (game != Game.Pokemon || language !in Languages) {
      return Result.failure(ScrydexException.Refused("not a game and language of this build"))
    }
    return withContext(dispatchers.io) { block() }
      .recoverCatching {
        throw when {
          it is ScrydexException.NoKey -> NoScrydexKeyException()
          it.isBadRequest -> RequestRejectedException()
          else -> it
        }
      }
  }

  private fun ScrydexResponse<ScrydexPage<ScrydexPokemonCard>>.toPageDto(): PageDto<CardDto> {
    val cards = cards()
    return PageDto(
      items = cards,
      page = value.page,
      pageSize = value.pageSize,
      count = cards.size,
      totalCount = value.totalCount,
      nextPage = value.nextPage,
    )
  }

  private fun ScrydexResponse<ScrydexPage<ScrydexPokemonCard>>.cards(): List<CardDto> {
    value.logUnreadable()
    return value.items.toDtos(time)
  }

  /** No result says that there are any. */
  private fun ScrydexPage<*>.logUnreadable() {
    if (unreadable.isNotEmpty()) bark(LogPriority.WARN) { "Scrydex sent what cannot be read: $unreadable" }
  }

  /** Without Pokémon TCG Pocket's. Not every request can leave them out. */
  private fun List<ScrydexPokemonCard>.toDtos(time: Instant): List<CardDto> {
    if (any { card -> card.variants.any { variant -> variant.prices.any { it.type == "graded" } } }) {
      hasGradedPrices.value = true
    }
    return filter { it.expansion?.isOnlineOnly != true }.map {
      it.toCardDto(
        receivedAt = time,
        hasGradedPrices = hasGradedPrices.value,
        nextPriceRefreshNotBefore = time + CatalogFreshness.Prices,
      )
    }
  }

  /**
   * The server's, because newer prices replace stored ones by it, and the device's clock can be wrong. That one is used
   * if the server sends no time: prices without one could not be stored, and would be paid for again.
   */
  private val ScrydexResponse<*>.time: Instant get() = answeredAt ?: fatherTime.nowInstant()

  private inner class ExpansionList(language: String) {

    private val pages = PagedCall(requests) { ScrydexRequest.Expansions(language, it) }
    private val mutex = Mutex()
    private var last: List<ExpansionDto>? = null

    suspend fun fetch(): Result<List<ExpansionDto>> = mutex.withLock { fetchLocked() }

    /** The last list, or a new one if there is none since the app started. */
    suspend fun get(): Result<List<ExpansionDto>> = mutex.withLock { last?.let { Result.success(it) } ?: fetchLocked() }

    private suspend fun fetchLocked() = pages.fetch()
      .map { answers -> answers.flatMap { it.expansions() } }
      .onSuccess { last = it }

    /** Without Pokémon TCG Pocket's, which cannot be in a real deck. */
    private fun ScrydexResponse<ScrydexPage<ScrydexExpansion>>.expansions(): List<ExpansionDto> {
      value.logUnreadable()
      return value.items.filterNot { it.isOnlineOnly }.map { it.toExpansionDto(time) }
    }
  }

  private companion object {
    /** What this build supports, as the backend's config says it for its own. */
    val Languages = listOf("en", "ja")
  }
}

private fun List<CardDto>.toPrices(): Map<String, Map<String, VariantPricesDto>> = associate { card ->
  card.id to card.variants.associate {
    it.name to VariantPricesDto(it.rawPrices, it.gradedPrices, it.pricesFetchedAt, it.nextPriceRefreshNotBefore)
  }
}

private fun notFound(credits: ScrydexCredits = ScrydexCredits(cost = null, remaining = null)) =
  ScrydexException.NotFound(credits)

private val Throwable.isBadRequest: Boolean get() = this is ScrydexException.Rejected && status == 400

private fun ScrydexQuery.Reason.toException(): CatalogRefusedException = when (this) {
  ScrydexQuery.Reason.Character -> UnsearchableTextException()
  ScrydexQuery.Reason.Query -> UnsupportedSearchException()
}
