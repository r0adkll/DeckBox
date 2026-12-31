package app.deckbox.features.collection.test.user

import app.deckbox.core.cards.Card
import app.deckbox.core.cards.CardKey
import app.deckbox.core.cards.ExpansionKey
import app.deckbox.features.collection.api.user.CollectedCount
import app.deckbox.features.collection.api.user.CollectedVariant
import app.deckbox.features.collection.api.user.UserCollectionRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

/** Serves what a test sets, and records writes in [invocations] without applying them. */
class FakeUserCollectionRepository : UserCollectionRepository {

  val variants = MutableStateFlow<Map<CardKey, List<CollectedVariant>>>(emptyMap())
  override fun observeCard(card: CardKey): Flow<List<CollectedVariant>> = variants.map { it[card].orEmpty() }

  val counts = MutableStateFlow<Map<CardKey, Int>>(emptyMap())
  override fun observeCounts(): Flow<Map<CardKey, Int>> = counts

  val expansionCounts = MutableStateFlow<Map<ExpansionKey, CollectedCount>>(emptyMap())
  override fun observeExpansionCounts(): Flow<Map<ExpansionKey, CollectedCount>> = expansionCounts

  val invocations = mutableListOf<Invocation>()

  /** What the writes that can find too few copies return. */
  var hasEnoughCopies = true

  override suspend fun quickAdd(card: Card, variant: String, count: Int) {
    invocations += Invocation.QuickAdd(card.key, variant, count)
  }

  override suspend fun quickRemove(card: CardKey, variant: String, count: Int): Boolean =
    record(Invocation.QuickRemove(card, variant, count))

  override suspend fun remove(entryId: String, count: Int): Boolean = record(Invocation.Remove(entryId, count))

  override suspend fun refineToCondition(entryId: String, count: Int, condition: String): Boolean =
    record(Invocation.RefineToCondition(entryId, count, condition))

  override suspend fun refineToGrade(entryId: String, count: Int, company: String, grade: String): Boolean =
    record(Invocation.RefineToGrade(entryId, count, company, grade))

  private fun record(invocation: Invocation): Boolean {
    invocations += invocation
    return hasEnoughCopies
  }

  sealed interface Invocation {
    data class QuickAdd(val card: CardKey, val variant: String, val count: Int) : Invocation
    data class QuickRemove(val card: CardKey, val variant: String, val count: Int) : Invocation
    data class Remove(val entryId: String, val count: Int) : Invocation
    data class RefineToCondition(val entryId: String, val count: Int, val condition: String) : Invocation
    data class RefineToGrade(val entryId: String, val count: Int, val company: String, val grade: String) : Invocation
  }
}
