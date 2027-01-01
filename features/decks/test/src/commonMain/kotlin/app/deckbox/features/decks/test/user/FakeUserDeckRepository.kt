package app.deckbox.features.decks.test.user

import app.deckbox.core.cards.Card
import app.deckbox.core.cards.CardKey
import app.deckbox.core.cards.Stacked
import app.deckbox.core.decks.Deck
import app.deckbox.core.decks.DeckContents
import app.deckbox.core.games.Game
import app.deckbox.core.pricing.PriceRefresh
import app.deckbox.core.pricing.Valuation
import app.deckbox.features.decks.api.user.DeckSummary
import app.deckbox.features.decks.api.user.UserDeckRepository
import app.deckbox.games.api.Validation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map

/**
 * Serves what a test sets, whatever id is asked for, and records writes in [invocations]. Only [edit] is applied, to
 * [deck].
 */
class FakeUserDeckRepository : UserDeckRepository {

  /** Null until a test sets it, so that nothing is emitted. */
  val decks = MutableStateFlow<List<DeckSummary>?>(null)
  override fun observeDecks(): Flow<List<DeckSummary>> = decks.filterNotNull()

  val deck = MutableStateFlow<Deck?>(null)
  override fun observeDeck(deckId: String): Flow<Deck?> = deck

  val contents = MutableStateFlow<DeckContents?>(null)
  override fun observeContents(deckId: String): Flow<DeckContents?> = contents

  /** By format, for every deck that is not in [deckValidations]. */
  val validations = MutableStateFlow<Map<String?, Validation>>(emptyMap())

  /** By deck and then by format, where decks differ. */
  val deckValidations = MutableStateFlow<Map<String, Map<String?, Validation>>>(emptyMap())

  /** The decks whose checks were asked for. */
  val checkedDecks = mutableListOf<String>()

  override fun observeValidation(deckId: String): Flow<Validation?> {
    checkedDecks += deckId
    return validations.map { it[deck.value?.format] }
  }

  override fun observeValidations(deckId: String, formats: Set<String?>): Flow<Map<String?, Validation>?> {
    checkedDecks += deckId
    return combine(validations, deckValidations) { all, byDeck ->
      (byDeck[deckId] ?: all).filterKeys { it in formats }
    }
  }

  /** Null until a test sets it, so that nothing is emitted. */
  val value = MutableStateFlow<Valuation?>(null)
  override fun observeValue(deckId: String): Flow<Valuation> = value.filterNotNull()

  val priceRefresh = MutableStateFlow<PriceRefresh>(PriceRefresh.None)
  override fun observePriceRefresh(deckId: String): Flow<PriceRefresh> = priceRefresh

  /** Can suspend, to keep the refresh running. What it changes, such as [value], a test sets in here. */
  var onRefreshPrices: suspend (String) -> Result<Unit> = { Result.success(Unit) }

  /** The decks whose prices were asked for. */
  val priceRefreshes = mutableListOf<String>()
  override suspend fun refreshPrices(deckId: String): Result<Unit> {
    priceRefreshes += deckId
    return onRefreshPrices(deckId)
  }

  val invocations = mutableListOf<Invocation>()

  /** What the writes that need a deck return. */
  var exists = true

  var draftId = "draft-deck"
  override fun createDraft(game: Game): String {
    invocations += Invocation.CreateDraft(game)
    return draftId
  }

  override fun clearDrafts() {
    invocations += Invocation.ClearDrafts
  }

  override suspend fun edit(deckId: String, change: (Deck) -> Deck): Boolean {
    val current = deck.value ?: return false
    deck.value = change(current)
    return true
  }

  override suspend fun addCards(deckId: String, cards: List<Stacked<Card>>, board: String): Boolean =
    record(Invocation.AddCards(deckId, cards, board))

  override suspend fun addBoosterPack(deckId: String, boosterPackId: String, board: String): Boolean =
    record(Invocation.AddBoosterPack(deckId, boosterPackId, board))

  override suspend fun removeCopies(deckId: String, card: CardKey, count: Int, board: String): Boolean =
    record(Invocation.RemoveCopies(deckId, card, count, board))

  override suspend fun removeCard(deckId: String, card: CardKey, board: String): Boolean =
    record(Invocation.RemoveCard(deckId, card, board))

  var importedId = "imported-deck"
  override suspend fun import(game: Game, name: String, cards: List<Stacked<Card>>): String {
    invocations += Invocation.Import(game, name, cards)
    return importedId
  }

  var duplicatedId = "duplicated-deck"
  override suspend fun duplicate(deckId: String): String? =
    duplicatedId.takeIf { record(Invocation.Duplicate(deckId)) }

  override suspend fun delete(deckId: String) {
    invocations += Invocation.Delete(deckId)
  }

  private fun record(invocation: Invocation): Boolean {
    invocations += invocation
    return exists
  }

  sealed interface Invocation {
    data class CreateDraft(val game: Game) : Invocation
    data object ClearDrafts : Invocation
    data class AddCards(val deckId: String, val cards: List<Stacked<Card>>, val board: String) : Invocation
    data class AddBoosterPack(val deckId: String, val boosterPackId: String, val board: String) : Invocation
    data class RemoveCopies(val deckId: String, val card: CardKey, val count: Int, val board: String) : Invocation
    data class RemoveCard(val deckId: String, val card: CardKey, val board: String) : Invocation
    data class Import(val game: Game, val name: String, val cards: List<Stacked<Card>>) : Invocation
    data class Duplicate(val deckId: String) : Invocation
    data class Delete(val deckId: String) : Invocation
  }
}
