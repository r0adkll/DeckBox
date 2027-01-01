package app.deckbox.features.cards.api.catalog

import app.deckbox.core.cards.Card
import app.deckbox.core.cards.Stacked
import app.deckbox.core.pricing.PriceRefresh
import app.deckbox.core.pricing.Valuation
import app.deckbox.core.pricing.valuation
import kotlin.time.Instant
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map

/**
 * The value of [cards] at the stored prices, for the decks and booster packs of the user database, which cannot be
 * joined with the catalog. Design 0004, section 4. Never makes a request.
 *
 * A card that is not stored is valued as it is given. A snapshot has no prices, so it counts as not loaded, or as
 * missing once the catalog reported that.
 *
 * @param now for the age of the prices
 */
@OptIn(ExperimentalCoroutinesApi::class)
fun CatalogCardRepository.observeValue(cards: Flow<List<Stacked<Card>>>, now: () -> Instant): Flow<Valuation> =
  cards.flatMapLatest { held ->
    val keys = held.map { it.card.key }.distinct()
    combine(observeCards(keys), observeMissing(keys)) { stored, missing ->
      val byKey = stored.associate { it.card.key to it.card }
      held.map { it.copy(card = byKey[it.card.key] ?: it.card) }.valuation(now(), missing)
    }
  }.distinctUntilChanged()

/** Whether the prices of [cards] want a refresh. Never makes a request. */
@OptIn(ExperimentalCoroutinesApi::class)
fun CatalogCardRepository.observePriceRefresh(cards: Flow<List<Stacked<Card>>>): Flow<PriceRefresh> =
  cards.map { held -> held.map { it.card.key }.distinct() }
    .distinctUntilChanged()
    .flatMapLatest { keys -> observePriceRefresh(keys) }
    .distinctUntilChanged()

/** Refreshes the prices of the first list of [cards], where they want it. */
suspend fun CatalogCardRepository.refreshPrices(cards: Flow<List<Stacked<Card>>>): Result<Unit> =
  refreshPrices(cards.first().map { it.card.key }.distinct())
