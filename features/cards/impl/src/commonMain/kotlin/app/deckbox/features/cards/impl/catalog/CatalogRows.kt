package app.deckbox.features.cards.impl.catalog

import app.deckbox.backend.contract.ContractJson
import app.deckbox.backend.contract.search.CardQuery
import app.deckbox.backend.contract.search.Clause
import app.deckbox.core.cards.Card
import app.deckbox.core.catalog.CatalogFreshness
import app.deckbox.core.catalog.CatalogMode
import app.deckbox.core.catalog.Freshness
import app.deckbox.db.catalog.Card_variants
import app.deckbox.db.catalog.CatalogCard
import app.deckbox.db.catalog.CatalogDao
import app.deckbox.db.catalog.ResultRequest
import app.deckbox.db.catalog.Result_pages
import app.deckbox.db.mapping.toCard
import app.deckbox.features.cards.api.catalog.CardListing
import app.deckbox.features.cards.api.catalog.StoredCard
import app.deckbox.features.cards.api.catalog.StoredListing
import kotlin.time.Duration

/** The card in these rows, or null if it has to be fetched again to be read. */
internal fun CatalogCard.toStoredCard(mode: CatalogMode): StoredCard? = toCard()?.let { card ->
  StoredCard(
    card = card,
    details = Freshness(this.card.fetched_at, CatalogFreshness.cardDetails(mode)),
    prices = variants.mapNotNull { it.priceFreshness(mode) }.takeIf { it.isNotEmpty() }?.let { prices ->
      Freshness(fetchedAt = prices.minOf { it.fetchedAt }, staleAt = prices.minOf { it.staleAt })
    },
  )
}

/** Design 0001, section 6, "The next refresh time", and the price row of [CatalogFreshness]. */
private fun Card_variants.priceFreshness(mode: CatalogMode): Freshness? {
  val freshness = Freshness(prices_fetched_at ?: return null, CatalogFreshness.Prices)
  val notBefore = prices_refresh_not_before
  return if (mode == CatalogMode.Backend && notBefore != null) {
    freshness.copy(staleAt = maxOf(freshness.staleAt, notBefore))
  } else {
    freshness
  }
}

/**
 * The pages that can be read one after the other from the first. A page can be stored behind a gap: when it was on its
 * way while the listing was fetched again, or the catalog cleared. It counts again once the pages before it are stored.
 */
internal fun List<Result_pages>.withoutGaps(): List<Result_pages> {
  val byNumber = associateBy { it.page }
  return generateSequence(byNumber[FIRST_PAGE]) { page ->
    // Only forwards, so that a bad response cannot make this endless
    page.next_page?.takeIf { it > page.page }?.let(byNumber::get)
  }.toList()
}

/** The cards of [pages] of [request] that can be read, in order. */
internal suspend fun CatalogDao.listedCards(request: ResultRequest, pages: List<Result_pages>): List<Card> =
  pages.flatMap { resultPage(request, it.page)?.cards.orEmpty() }.mapNotNull { it.toCard() }

/** What these pages of one listing amount to, or null if its first page is not stored. */
internal fun List<Result_pages>.toStoredListing(window: Duration): StoredListing? = withoutGaps().let { pages ->
  val last = pages.lastOrNull() ?: return null
  StoredListing(
    totalCount = last.total_count,
    freshness = Freshness(pages.minOf { it.fetched_at }, window),
    storedPages = pages.size,
  )
}

internal fun CardListing.window(mode: CatalogMode): Duration = when (this) {
  is CardListing.OfExpansion -> CatalogFreshness.cardDetails(mode)
  is CardListing.Search -> CatalogFreshness.SearchResults
}

/** The canonical form of this listing, under which its pages are stored. Design 0001, section 8, "Result pages". */
internal fun CardListing.toResultRequest(): ResultRequest = when (this) {
  is CardListing.OfExpansion -> ResultRequest(expansion.game, expansion.language, "expansion:${expansion.id}")
  is CardListing.Search -> ResultRequest(
    game = game,
    language = language,
    request = "search:" + ContractJson.encodeToString(CardQuery.serializer(), query.canonical()),
  )
}

/** One spelling for the queries that ask the same: a card must match every clause, and any value of an `AnyOf`. */
private fun CardQuery.canonical() = copy(
  clauses = clauses.map { it.canonical() }
    .distinct()
    .sortedBy { ContractJson.encodeToString(Clause.serializer(), it) },
  descending = isDescending,
  page = 1,
)

private fun Clause.canonical(): Clause = when (this) {
  is Clause.AnyOf -> copy(values = values.distinct().sorted())
  is Clause.Not -> copy(clause = clause.canonical())
  is Clause.Contains, is Clause.Equals, is Clause.Range -> this
}
