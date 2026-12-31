package app.deckbox.db.mapping

import app.deckbox.backend.contract.GradedPriceDto
import app.deckbox.backend.contract.PricesDto
import app.deckbox.backend.contract.RawPriceDto
import app.deckbox.core.cards.CardKey
import app.deckbox.core.games.Game
import app.deckbox.db.catalog.CatalogDao
import app.deckbox.db.catalog.VariantPrices
import kotlin.time.Instant

/**
 * The prices in this response, for [CatalogDao.savePrices]. Design 0001, section 6.
 *
 * A variant whose raw prices the response left out is not in the list, so that its stored prices stay. A card whose id
 * cannot form a key is logged and left out.
 *
 * @param game the game and [language] that were asked for, which the response does not repeat
 */
fun PricesDto.toVariantPrices(game: Game, language: String): List<VariantPrices> = cards.flatMap { (id, variants) ->
  val card = orSkip("prices of ${game.slug}:$language:$id") { CardKey.of(game, language, id) }
    ?: return@flatMap emptyList()
  variants.mapNotNull { (name, prices) ->
    variantPrices(
      card = card,
      variant = name,
      raw = prices.rawPrices,
      graded = prices.gradedPrices,
      fetchedAt = prices.pricesFetchedAt,
      refreshNotBefore = prices.nextPriceRefreshNotBefore,
    )
  }
}

/**
 * Raw prices and their fetch time are stored together, and graded prices only with them. Of a response that breaks
 * this rule of the contract, the prices that would have no fetch time are left out. Design 0001, sections 4 and 6.
 */
internal fun variantPrices(
  card: CardKey,
  variant: String,
  raw: List<RawPriceDto>?,
  graded: List<GradedPriceDto>?,
  fetchedAt: Instant?,
  refreshNotBefore: Instant?,
): VariantPrices? {
  if (raw == null || fetchedAt == null) return null
  return VariantPrices(
    card = card,
    variant = variant,
    rawPrices = raw.map { it.toDomain() },
    gradedPrices = graded?.map { it.toDomain() },
    fetchedAt = fetchedAt,
    refreshNotBefore = refreshNotBefore,
  )
}
