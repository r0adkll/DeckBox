package app.deckbox.features.cards.test.user

import app.deckbox.core.cards.Card
import app.deckbox.core.cards.CardKey
import app.deckbox.features.cards.api.user.UserCardRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

class FakeUserCardRepository : UserCardRepository {

  /** The cards the user has. */
  val cards = MutableStateFlow<List<Card>>(emptyList())
  override fun observeCard(key: CardKey): Flow<Card?> = cards.map { cards -> cards.find { it.key == key } }

  var keepCurrentCalls = 0
  override fun keepCurrent() {
    keepCurrentCalls++
  }
}
