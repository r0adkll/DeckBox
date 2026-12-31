package app.deckbox.features.cards.api.catalog

import app.deckbox.core.cards.Card
import app.deckbox.core.model.Stacked
import app.deckbox.core.pricing.Valuation
import app.deckbox.core.pricing.valuation
import kotlin.time.Instant
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map

/**
 * The value of [cards] at the stored prices, for the decks and booster packs of the user database, which cannot be
 * joined with the catalog. Design 0004, section 4. Never makes a request.
 *
 * A card that the catalog does not have is valued as it is given. A snapshot has no prices, so it counts as not loaded.
 *
 * @param now for the age of the prices
 */
@OptIn(ExperimentalCoroutinesApi::class)
fun CatalogCardRepository.observeValue(cards: Flow<List<Stacked<Card>>>, now: () -> Instant): Flow<Valuation> =
  cards.flatMapLatest { held ->
    observeCards(held.map { it.card.key }.distinct()).map { stored ->
      val byKey = stored.associate { it.card.key to it.card }
      held.map { it.copy(card = byKey[it.card.key] ?: it.card) }.valuation(now())
    }
  }.distinctUntilChanged()
