package app.deckbox.features.decks.test

import app.deckbox.core.cards.Stacked
import app.deckbox.core.model.Card
import app.deckbox.core.model.Deck
import app.deckbox.features.decks.api.DeckRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map

/**
 * Serves [decks], and records mutations in [invocations] without applying them. [decks] is null until
 * a test sets it, so nothing is emitted; a failure is thrown to the collector.
 */
class FakeDeckRepository : DeckRepository {

  val invocations = mutableListOf<Invocation>()

  val decks = MutableStateFlow<Result<List<Deck>>?>(null)
  override fun observeDecks(): Flow<List<Deck>> {
    return decks.filterNotNull().map { it.getOrThrow() }
  }

  override suspend fun deleteDeck(deckId: String) {
    invocations += Invocation.Delete(deckId)
  }

  var duplicatedDeckId = "duplicated-deck"
  override suspend fun duplicateDeck(deckId: String): String {
    invocations += Invocation.Duplicate(deckId)
    return duplicatedDeckId
  }

  var importedDeckId = "imported-deck"
  override suspend fun importDeck(name: String, cards: List<Stacked<Card>>): String {
    invocations += Invocation.Import(name, cards)
    return importedDeckId
  }

  sealed interface Invocation {
    data class Delete(val deckId: String) : Invocation
    data class Duplicate(val deckId: String) : Invocation
    data class Import(val name: String, val cards: List<Stacked<Card>>) : Invocation
  }
}
