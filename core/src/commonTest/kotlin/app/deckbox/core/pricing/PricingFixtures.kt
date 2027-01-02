package app.deckbox.core.pricing

import app.deckbox.core.cards.Card
import app.deckbox.core.cards.CardAttributes
import app.deckbox.core.cards.CardKey
import app.deckbox.core.cards.CardVariant
import app.deckbox.core.cards.JapaneseCard
import app.deckbox.core.cards.Price
import app.deckbox.core.cards.VariantAttributes
import kotlin.time.Instant

internal val FetchedAt = Instant.parse("2026-12-21T09:30:00Z")

internal fun raw(
  market: Double?,
  condition: String = "NM",
  currency: String = "USD",
  low: Double? = null,
) = Price.Raw(condition = condition, market = market, low = low, currency = currency)

/** A variant whose prices were fetched. With no [rows], they were fetched and there are none. */
internal fun fetched(name: String, vararg rows: Price.Raw, at: Instant = FetchedAt) =
  neverFetched(name).copy(rawPrices = rows.toList(), pricesFetchedAt = at)

internal fun neverFetched(name: String) =
  CardVariant(name = name, images = emptyList(), attributes = VariantAttributes())

internal fun graded(market: Double) =
  Price.Graded(company = "PSA", grade = "10", market = market, low = null, mid = null, high = null, currency = "USD")

/** A Japanese card. See [inEnglish]. */
internal fun card(vararg variants: CardVariant): Card = JapaneseCard.copy(variants = variants.toList())

internal fun Card.inEnglish(): Card = copy(key = CardKey.of(key.game, "en", key.id))

internal fun unreadableCard(vararg variants: CardVariant): Card =
  card(*variants).copy(attributes = CardAttributes.Unreadable)

/** A card with one variant and one near-mint price. */
internal fun pricedCard(market: Double, currency: String = "USD", at: Instant = FetchedAt): Card =
  card(fetched("normal", raw(market, currency = currency), at = at))
