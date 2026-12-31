package app.deckbox.features.boosterpacks.test.user

import app.deckbox.core.cards.Card
import app.deckbox.core.cards.CardKey
import app.deckbox.core.decks.BoosterPack
import app.deckbox.core.games.Game
import app.deckbox.core.model.Stacked
import app.deckbox.core.pricing.PriceRefresh
import app.deckbox.core.pricing.Valuation
import app.deckbox.features.boosterpacks.api.user.BoosterPackSummary
import app.deckbox.features.boosterpacks.api.user.UserBoosterPackRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filterNotNull

/**
 * Serves what a test sets, whatever id is asked for, and records writes in [invocations] without applying them.
 */
class FakeUserBoosterPackRepository : UserBoosterPackRepository {

  /** Null until a test sets it, so that nothing is emitted. */
  val boosterPacks = MutableStateFlow<List<BoosterPackSummary>?>(null)
  override fun observeBoosterPacks(): Flow<List<BoosterPackSummary>> = boosterPacks.filterNotNull()

  val boosterPack = MutableStateFlow<BoosterPack?>(null)
  override fun observeBoosterPack(id: String): Flow<BoosterPack?> = boosterPack

  val cards = MutableStateFlow<List<Stacked<Card>>>(emptyList())
  override fun observeCards(id: String): Flow<List<Stacked<Card>>> = cards

  /** Null until a test sets it, so that nothing is emitted. */
  val value = MutableStateFlow<Valuation?>(null)
  override fun observeValue(id: String): Flow<Valuation> = value.filterNotNull()

  val priceRefresh = MutableStateFlow<PriceRefresh>(PriceRefresh.None)
  override fun observePriceRefresh(id: String): Flow<PriceRefresh> = priceRefresh

  /** Can suspend, to keep the refresh running. What it changes, such as [value], a test sets in here. */
  var onRefreshPrices: suspend (String) -> Result<Unit> = { Result.success(Unit) }

  /** The packs whose prices were asked for. */
  val priceRefreshes = mutableListOf<String>()
  override suspend fun refreshPrices(id: String): Result<Unit> {
    priceRefreshes += id
    return onRefreshPrices(id)
  }

  val invocations = mutableListOf<Invocation>()

  /** What the writes that need a pack return. */
  var exists = true

  var draftId = "draft-pack"
  override fun createDraft(game: Game): String {
    invocations += Invocation.CreateDraft(game)
    return draftId
  }

  override fun clearDrafts() {
    invocations += Invocation.ClearDrafts
  }

  override suspend fun rename(id: String, name: String): Boolean = record(Invocation.Rename(id, name))

  override suspend fun addCards(id: String, cards: List<Stacked<Card>>): Boolean =
    record(Invocation.AddCards(id, cards))

  override suspend fun removeCopies(id: String, card: CardKey, count: Int): Boolean =
    record(Invocation.RemoveCopies(id, card, count))

  var duplicatedId = "duplicated-pack"
  override suspend fun duplicate(id: String): String? = duplicatedId.takeIf { record(Invocation.Duplicate(id)) }

  override suspend fun delete(id: String) {
    invocations += Invocation.Delete(id)
  }

  private fun record(invocation: Invocation): Boolean {
    invocations += invocation
    return exists
  }

  sealed interface Invocation {
    data class CreateDraft(val game: Game) : Invocation
    data object ClearDrafts : Invocation
    data class Rename(val id: String, val name: String) : Invocation
    data class AddCards(val id: String, val cards: List<Stacked<Card>>) : Invocation
    data class RemoveCopies(val id: String, val card: CardKey, val count: Int) : Invocation
    data class Duplicate(val id: String) : Invocation
    data class Delete(val id: String) : Invocation
  }
}
