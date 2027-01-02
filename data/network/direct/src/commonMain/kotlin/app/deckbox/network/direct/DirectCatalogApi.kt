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
import app.deckbox.core.catalog.askedByUser
import app.deckbox.core.catalog.isAskedByUser
import app.deckbox.core.coroutines.DispatcherProvider
import app.deckbox.core.games.Game
import app.deckbox.core.logging.LogPriority
import app.deckbox.core.logging.bark
import app.deckbox.core.time.FatherTime
import app.deckbox.core.time.nowInstant
import app.deckbox.network.catalog.CatalogApi
import app.deckbox.network.catalog.CatalogRefusedException
import app.deckbox.network.catalog.ChargedFailureException
import app.deckbox.network.catalog.ChargedFailures
import app.deckbox.network.catalog.NoScrydexKeyException
import app.deckbox.network.catalog.RequestRejectedException
import app.deckbox.network.catalog.UnsearchableTextException
import app.deckbox.network.catalog.UnsupportedSearchException
import kotlin.time.Instant
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.updateAndGet
import kotlinx.coroutines.withContext

/**
 * The catalog straight from Scrydex, paid for with the user's credits. Design 0002, "Direct mode" has the requests of
 * each call and what they cost.
 *
 * **Every call but [getConfig] can cost credits each time it is made.** So a caller makes one only for data that is not
 * stored, or when the user has seen the cost. Only these are free:
 *
 * - [getExpansion], once the list of expansions was fetched
 * - a request that failed and was paid for, see below
 * - a list that was paid for and that no caller received, such as the one that [getExpansion] fetched for itself:
 *   [getExpansions] gives it once, and then fetches again
 * - a call that joins the same one while that is running
 *
 * A call that is [askedByUser] is never one of the first three.
 *
 * Failures are [DailyCreditLimitReachedException], [NoScrydexKeyException], [CatalogRefusedException] for what
 * cannot succeed, and otherwise a [ScrydexException]. One that was paid for is the cause of a [ChargedFailureException].
 * It is returned again without sending the same request, as [ChargedFailures] says.
 *
 * @param keySaves [ScrydexCredentialStore.saves] of the store that [api] has its key from
 * @param scope lives as long as the app. Requests run in it, so that callers can share them
 */
internal class DirectCatalogApi(
  api: ScrydexApi,
  ledger: CreditLedger,
  keySaves: StateFlow<Int>,
  private val fatherTime: FatherTime,
  private val dispatchers: DispatcherProvider,
  scope: CoroutineScope,
) : CatalogApi, ChargedFailures {

  private val calls = SharedCalls(scope, dispatchers.io)
  private val requests = PaidRequests(api, ledger, calls, keySaves)

  private val expansionLists = Languages.associateWith { ExpansionList(it) }

  /** By language and expansion. They stay, because each knows how many pages to reserve the next time. */
  private val expansionPrices =
    MutableStateFlow(emptyMap<Pair<String, String>, PagedCall<ScrydexPokemonCard, PricesDto>>())

  /** Whether the user's plan has them. Not known before an answer has some. */
  private val hasGradedPrices = MutableStateFlow(false)

  /** Also if something on the way to the screen has wrapped [failure]. */
  override fun forget(failure: Throwable) = generateSequence(failure) { it.cause }
    .filterIsInstance<ChargedFailureException>()
    .forEach { requests.forget(it.request) }

  override suspend fun getConfig(): Result<ConfigDto> {
    val pokemon = GameConfigDto(Game.Pokemon.slug, Languages, hasGradedPrices = hasGradedPrices.value)
    return Result.success(ConfigDto(listOf(pokemon)))
  }

  override suspend fun getExpansions(game: Game, language: String): Result<List<ExpansionDto>> =
    call(game, language) { expansionLists.getValue(language).fetch() }.map { it.take() }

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
        if (key in calls) calls else calls + (key to pricesOf(language, expansionId))
      }.getValue(key)
      pages.fetch()
    }.map { it.take() }

  private fun pricesOf(language: String, expansionId: String) = PagedCall(
    requests = requests,
    calls = calls,
    request = { ScrydexRequest.ExpansionCards(language, expansionId, it) },
    transform = { answers -> PricesDto(answers.flatMap { it.cards() }.toPrices()) },
  )

  override suspend fun getCard(game: Game, language: String, id: String): Result<CardDto> = call(game, language) {
    fun ScrydexResponse<ScrydexPokemonCard>.toDto() = listOf(value).toDtos(time).find { it.language == language }
    // Scrydex has the card, but the app must not show it, and never will
    requests.send(ScrydexRequest.Card(language, id)) { if (it.toDto() == null) notFound(it.credits) else null }
      .mapCatching { it.toDto() ?: throw notFound(it.credits) }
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
            .recoverCatching { throw if (it.cannotSucceed) UnsupportedSearchException() else it }
      }
    }

  override suspend fun getPrices(game: Game, language: String, ids: List<String>): Result<PricesDto> =
    call(game, language) { batch(language, ids).map { PricesDto(it.items.toPrices(), it.missing) } }

  private suspend fun batch(language: String, ids: List<String>): Result<CardBatchDto> {
    val asked = ids.toSet()
    if (asked.size > CreditCosts.CARDS_PER_PAGE) return Result.failure(RequestRejectedException())
    // Scrydex can have no card with any other id, and one of those would make the client refuse all of them
    val request = ScrydexRequest.Cards(asked.filterTo(mutableSetOf(), ScrydexApi::canBeId))
    if (request.ids.isEmpty()) return Result.success(CardBatchDto(emptyList(), missing = asked.toList()))
    return requests.send(request).map { answer ->
      val cards = answer.cards().filter { it.language == language }
      val unreadable = answer.value.unreadable
      // Scrydex has those that could not be read. Without the id of one, any card can be it.
      val known = if (null in unreadable) request.ids else cards.map { it.id } + unreadable
      CardBatchDto(cards, missing = asked.filter { it !in known })
    }
  }

  /** Off the main thread: the key may have to be read, and an answer is large. */
  private suspend fun <T> call(game: Game, language: String, block: suspend () -> Result<T>): Result<T> {
    if (game != Game.Pokemon || language !in Languages) {
      return Result.failure(RequestRejectedException())
    }
    return withContext(dispatchers.io) { block() }
      .recoverCatching {
        throw when {
          it is ScrydexException.NoKey -> NoScrydexKeyException()
          it.cannotSucceed -> RequestRejectedException()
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

    private val pages = PagedCall(
      requests = requests,
      calls = calls,
      request = { ScrydexRequest.Expansions(language, it) },
      transform = { answers -> answers.flatMap { it.expansions() }.also { last = it } },
    )

    /** It does not age: nothing but the next [fetch] replaces it. */
    @Volatile
    private var last: List<ExpansionDto>? = null

    suspend fun fetch() = pages.fetch()

    /** The last list, or a new one if there is none since the app started. That one is left for [fetch] to give. */
    suspend fun get(): Result<List<ExpansionDto>> =
      last?.takeUnless { isAskedByUser() }?.let { Result.success(it) } ?: pages.fetch().map { it.value }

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

/** Scrydex or the client refuses the request itself, so sending it again changes nothing. */
private val Throwable.cannotSucceed: Boolean
  get() = when (this) {
    is ChargedFailureException -> cause.cannotSucceed
    is ScrydexException.Rejected -> status == 400
    else -> this is ScrydexException.Refused
  }

private fun ScrydexQuery.Reason.toException(): CatalogRefusedException = when (this) {
  ScrydexQuery.Reason.Character -> UnsearchableTextException()
  ScrydexQuery.Reason.Query -> UnsupportedSearchException()
}
