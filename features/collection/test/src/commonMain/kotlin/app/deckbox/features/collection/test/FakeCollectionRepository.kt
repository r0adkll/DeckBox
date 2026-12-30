package app.deckbox.features.collection.test

import app.deckbox.core.model.CardId
import app.deckbox.core.model.Collection
import app.deckbox.core.model.CollectionCount
import app.deckbox.core.model.ExpansionId
import app.deckbox.features.collection.api.CollectionRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filterNotNull

/**
 * Serves [collection], [cardCount] and [expansionCollection], and records increments in [increments]
 * without applying them. Each flow is null until a test sets it, so nothing is emitted.
 */
class FakeCollectionRepository : CollectionRepository {

  val collection = MutableStateFlow<Collection<ExpansionId>?>(null)
  override fun observeCollection(): Flow<Collection<ExpansionId>> = collection.filterNotNull()

  val cardCount = MutableStateFlow<CollectionCount?>(null)
  val observedCardIds = mutableListOf<String>()
  override fun observeCollectionForCard(cardId: String): Flow<CollectionCount> {
    observedCardIds += cardId
    return cardCount.filterNotNull()
  }

  val expansionCollection = MutableStateFlow<Collection<CardId>?>(null)
  val observedExpansionIds = mutableListOf<ExpansionId>()
  override fun observeCollectionForExpansion(expansionId: ExpansionId): Flow<Collection<CardId>> {
    observedExpansionIds += expansionId
    return expansionCollection.filterNotNull()
  }

  val increments = mutableListOf<Increment>()
  override suspend fun incrementCounts(
    cardId: String,
    normal: Int,
    holofoil: Int,
    reverseHolofoil: Int,
    firstEditionNormal: Int,
    firstEditionHolofoil: Int,
  ) {
    increments += Increment(
      cardId = cardId,
      normal = normal,
      holofoil = holofoil,
      reverseHolofoil = reverseHolofoil,
      firstEditionNormal = firstEditionNormal,
      firstEditionHolofoil = firstEditionHolofoil,
    )
  }

  data class Increment(
    val cardId: String,
    val normal: Int = 0,
    val holofoil: Int = 0,
    val reverseHolofoil: Int = 0,
    val firstEditionNormal: Int = 0,
    val firstEditionHolofoil: Int = 0,
  )
}
