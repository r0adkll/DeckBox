package app.deckbox.features.cards.test

import app.deckbox.core.model.Card
import app.deckbox.core.model.Expansion
import app.deckbox.features.cards.api.ExpansionCardRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first

/**
 * Serves [cards] for every expansion. It is null until a test sets it, so [getCards] suspends; a
 * failure is thrown to the caller.
 */
class FakeExpansionCardRepository : ExpansionCardRepository {

  val cards = MutableStateFlow<Result<List<Card>>?>(null)
  val requestedExpansions = mutableListOf<Expansion>()
  override suspend fun getCards(expansion: Expansion): List<Card> {
    requestedExpansions += expansion
    return cards.filterNotNull().first().getOrThrow()
  }
}
