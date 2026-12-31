package app.deckbox.db.mapping

import app.deckbox.backend.contract.CardDto
import app.deckbox.backend.contract.ImageDto
import app.deckbox.backend.contract.PageDto
import app.deckbox.backend.contract.VariantDto
import app.deckbox.core.cards.Card
import app.deckbox.core.cards.CardImage
import app.deckbox.core.cards.CardKey
import app.deckbox.core.cards.CardVariant
import app.deckbox.core.cards.ExpansionKey
import app.deckbox.core.cards.Legality
import app.deckbox.core.cards.VariantAttributes
import app.deckbox.core.cards.belongsTo
import app.deckbox.core.pricing.nearMint
import app.deckbox.db.catalog.Card_variants
import app.deckbox.db.catalog.Cards
import app.deckbox.db.catalog.CatalogCard
import app.deckbox.db.catalog.CatalogDao
import app.deckbox.db.catalog.Expansions
import app.deckbox.db.catalog.ResultRequest
import kotlin.time.Instant

/**
 * The rows of this card. Design 0001, sections 2 and 6.
 *
 * Prices that the response left out are null in the rows, which [CatalogDao.saveCards] reads as "keep the stored
 * ones". Attributes of a game this build does not know become `Unreadable`.
 *
 * @param fetchedAt when the card was received. The age of its prices comes from the response instead.
 * @throws IllegalArgumentException if the game is unknown, an id cannot form a key, or the attributes are another
 * game's
 */
fun CardDto.toCatalogCard(fetchedAt: Instant): CatalogCard {
  val key = CardKey.of(gameOf(game), language, id)
  val expansionKey = ExpansionKey.of(key.game, language, expansion.id)
  val attributes = attributes.toDomain(canonicalIncomplete)
  require(attributes.belongsTo(key.game)) { "The attributes of ${key.value} are another game's" }

  val variantRows = variants.mapIndexed { position, variant -> variant.toRow(key, position) }
  val headline = variantRows.firstNotNullOfOrNull { it.raw_prices?.nearMint() }
  return CatalogCard(
    card = Cards(
      key = key,
      game = key.game,
      language = key.language,
      id = key.id,
      expansion_key = expansionKey,
      name = name,
      name_en = nameEn,
      number = number,
      printed_number = printedNumber,
      sort_order = sortOrder,
      rarity = rarity,
      rarity_code = rarityCode,
      artist = artist,
      images = images.map { it.toDomain() },
      rules = rules,
      legalities = legalities.mapValues { Legality(it.value) },
      attributes = attributes,
      headline_price = headline?.market,
      headline_currency = headline?.currency,
      fetched_at = fetchedAt,
    ),
    expansion = expansion.toRow(expansionKey, fetchedAt),
    variants = variantRows,
  )
}

/** The rows of these cards, in order. One that [toCatalogCard] refuses is logged and left out. */
fun List<CardDto>.toCatalogCards(fetchedAt: Instant): List<CatalogCard> = mapNotNull { card ->
  orSkip("card ${card.game}:${card.language}:${card.id}") { card.toCatalogCard(fetchedAt) }
}

/** Stores [page] as a page of [request]. A card that cannot be mapped is left out; the counts are as delivered. */
suspend fun CatalogDao.saveResultPage(request: ResultRequest, page: PageDto<CardDto>, fetchedAt: Instant) =
  saveResultPage(
    request = request,
    page = page.page,
    count = page.count,
    totalCount = page.totalCount,
    nextPage = page.nextPage,
    fetchedAt = fetchedAt,
    cards = page.items.toCatalogCards(fetchedAt),
  )

/**
 * This card as if it had been stored and read back, for a snapshot. Its prices are only those of the response.
 *
 * @param storedExpansion the card's expansion in the catalog, which fills an English name or code that the response
 * lacks (design 0001, section 8)
 * @throws IllegalArgumentException as [toCatalogCard] does, or if [storedExpansion] is not the card's expansion
 */
fun CardDto.toCard(storedExpansion: Expansions? = null): Card {
  // The fetch time is not part of the domain card, so any will do
  val rows = toCatalogCard(fetchedAt = updatedAt)
  require(storedExpansion == null || storedExpansion.key == rows.expansion.key) {
    "${storedExpansion?.key?.value} is not the expansion of ${rows.card.key.value}"
  }
  return rows.copy(
    expansion = rows.expansion.copy(
      name_en = rows.expansion.name_en ?: storedExpansion?.name_en,
      code = rows.expansion.code ?: storedExpansion?.code,
    ),
  ).toCardOrThrow()
}

/**
 * The card in these rows, with its expansion as stored. Null, and logged, if the rows contradict each other, so that
 * the caller fetches the card again. Design 0001, section 2.3.
 */
fun CatalogCard.toCard(): Card? = orSkip("rows of ${card.key.value}") { toCardOrThrow() }

private fun CatalogCard.toCardOrThrow(): Card {
  require(card.attributes.belongsTo(card.game)) { "The attributes are another game's" }
  return Card(
    key = card.key,
    name = card.name,
    nameEn = card.name_en,
    number = card.number,
    printedNumber = card.printed_number,
    sortOrder = card.sort_order,
    rarity = card.rarity,
    rarityCode = card.rarity_code,
    artist = card.artist,
    rules = card.rules,
    images = card.images,
    expansion = expansion.toSummary(),
    legalities = card.legalities,
    variants = variants.map { it.toDomain() },
    attributes = card.attributes,
  )
}

/**
 * Raw prices and their fetch time are stored together, and graded prices only with them. Of a response that breaks
 * this rule of the contract, the prices that would have no fetch time are left out. Design 0001, sections 4 and 6.
 */
private fun VariantDto.toRow(card: CardKey, position: Int): Card_variants {
  val hasPrices = rawPrices != null && pricesFetchedAt != null
  return Card_variants(
    card_key = card,
    name = name,
    position = position,
    images = images.map { it.toDomain() },
    attributes = VariantAttributes(printings = attributes.printings, borderColor = attributes.borderColor),
    raw_prices = rawPrices?.takeIf { hasPrices }?.map { it.toDomain() },
    graded_prices = gradedPrices?.takeIf { hasPrices }?.map { it.toDomain() },
    prices_fetched_at = pricesFetchedAt?.takeIf { hasPrices },
    prices_refresh_not_before = nextPriceRefreshNotBefore?.takeIf { hasPrices },
  )
}

private fun Card_variants.toDomain() = CardVariant(
  name = name,
  images = images,
  attributes = attributes,
  rawPrices = raw_prices,
  gradedPrices = graded_prices,
  pricesFetchedAt = prices_fetched_at,
)

private fun ImageDto.toDomain() = CardImage(type = type, small = small, medium = medium, large = large)
