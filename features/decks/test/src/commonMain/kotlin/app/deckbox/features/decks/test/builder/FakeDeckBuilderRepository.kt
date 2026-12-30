package app.deckbox.features.decks.test.builder

import app.deckbox.core.model.Deck
import app.deckbox.features.decks.api.builder.DeckBuilderRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map

/**
 * Serves [session], and records mutations in [invocations] without applying them. [session] is null
 * until a test sets it, so nothing is emitted; a failure is thrown to the collector.
 */
class FakeDeckBuilderRepository : DeckBuilderRepository {

  val invocations = mutableListOf<Invocation>()

  var nextSessionId = "new-deck"
  override fun createSession(): String {
    invocations += Invocation.CreateSession
    return nextSessionId
  }

  val session = MutableStateFlow<Result<Deck>?>(null)
  val observedDeckIds = mutableListOf<String>()
  override fun observeSession(deckId: String): Flow<Deck> {
    observedDeckIds += deckId
    return session.filterNotNull().map { it.getOrThrow() }
  }

  override fun editName(deckId: String, name: String) {
    invocations += Invocation.EditName(deckId, name)
  }

  override fun editDescription(deckId: String, description: String) {
    invocations += Invocation.EditDescription(deckId, description)
  }

  override fun addTag(deckId: String, tag: String) {
    invocations += Invocation.AddTag(deckId, tag)
  }

  override fun removeTag(deckId: String, tag: String) {
    invocations += Invocation.RemoveTag(deckId, tag)
  }

  override fun incrementCard(deckId: String, cardId: String, amount: Int) {
    invocations += Invocation.IncrementCard(deckId, cardId, amount)
  }

  override fun decrementCard(deckId: String, cardId: String, amount: Int) {
    invocations += Invocation.DecrementCard(deckId, cardId, amount)
  }

  override fun removeCard(deckId: String, cardId: String) {
    invocations += Invocation.RemoveCard(deckId, cardId)
  }

  override fun addBoosterPack(deckId: String, boosterPackId: String) {
    invocations += Invocation.AddBoosterPack(deckId, boosterPackId)
  }

  sealed interface Invocation {
    data object CreateSession : Invocation
    data class EditName(val deckId: String, val name: String) : Invocation
    data class EditDescription(val deckId: String, val description: String) : Invocation
    data class AddTag(val deckId: String, val tag: String) : Invocation
    data class RemoveTag(val deckId: String, val tag: String) : Invocation
    data class IncrementCard(val deckId: String, val cardId: String, val amount: Int) : Invocation
    data class DecrementCard(val deckId: String, val cardId: String, val amount: Int) : Invocation
    data class RemoveCard(val deckId: String, val cardId: String) : Invocation
    data class AddBoosterPack(val deckId: String, val boosterPackId: String) : Invocation
  }
}
