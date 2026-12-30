package app.deckbox.features.boosterpacks.test

import app.deckbox.core.model.BoosterPack
import app.deckbox.features.boosterpacks.api.BoosterPackRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map

/**
 * Serves [boosterPacks] and [boosterPack], and records mutations in [invocations] without applying
 * them. Each flow is null until a test sets it, so nothing is emitted; a failure is thrown to the
 * collector.
 */
class FakeBoosterPackRepository : BoosterPackRepository {

  val invocations = mutableListOf<Invocation>()

  var nextSessionId = "new-booster-pack"
  override fun createSession(): String {
    invocations += Invocation.CreateSession
    return nextSessionId
  }

  val boosterPacks = MutableStateFlow<Result<List<BoosterPack>>?>(null)
  override fun observeBoosterPacks(): Flow<List<BoosterPack>> {
    return boosterPacks.filterNotNull().map { it.getOrThrow() }
  }

  val boosterPack = MutableStateFlow<Result<BoosterPack>?>(null)
  val observedIds = mutableListOf<String>()
  override fun observeBoosterPack(id: String): Flow<BoosterPack> {
    observedIds += id
    return boosterPack.filterNotNull().map { it.getOrThrow() }
  }

  override fun editName(id: String, name: String) {
    invocations += Invocation.EditName(id, name)
  }

  override fun incrementCard(id: String, cardId: String, amount: Int) {
    invocations += Invocation.IncrementCard(id, cardId, amount)
  }

  override fun decrementCard(id: String, cardId: String, amount: Int) {
    invocations += Invocation.DecrementCard(id, cardId, amount)
  }

  override fun delete(id: String) {
    invocations += Invocation.Delete(id)
  }

  override fun duplicate(id: String) {
    invocations += Invocation.Duplicate(id)
  }

  sealed interface Invocation {
    data object CreateSession : Invocation
    data class EditName(val id: String, val name: String) : Invocation
    data class IncrementCard(val id: String, val cardId: String, val amount: Int) : Invocation
    data class DecrementCard(val id: String, val cardId: String, val amount: Int) : Invocation
    data class Delete(val id: String) : Invocation
    data class Duplicate(val id: String) : Invocation
  }
}
