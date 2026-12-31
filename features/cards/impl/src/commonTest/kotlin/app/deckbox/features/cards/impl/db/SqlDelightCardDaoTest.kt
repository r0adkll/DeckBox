package app.deckbox.features.cards.impl.db

import app.cash.turbine.test
import app.deckbox.DeckBoxDatabase
import app.deckbox.common.test.coroutines.asTestDispatcherProvider
import app.deckbox.common.test.db.testDb
import app.deckbox.common.test.fixtures.testCard
import app.deckbox.common.test.fixtures.testExpansion
import app.deckbox.core.cards.stack
import app.deckbox.core.model.Card
import app.deckbox.core.model.Type
import app.deckbox.sqldelight.Booster_pack_join
import app.deckbox.sqldelight.Booster_packs
import app.deckbox.sqldelight.Deck_card_join
import app.deckbox.sqldelight.Decks
import assertk.assertFailure
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.containsExactlyInAnyOrder
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isNotNull
import assertk.assertions.isNull
import assertk.assertions.isTrue
import kotlin.test.Test
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.datetime.LocalDateTime

/**
 * Covers the parts of [SqlDelightCardDao] that read or write user data: favorites, the cards of decks
 * and booster packs, and what saving or deleting a card does to the user data that points at it.
 */
class SqlDelightCardDaoTest {

  // region Favorites

  @Test
  fun aCardIsNotAFavoriteByDefault() = testDb { db ->
    val dao = dao(db)
    dao.insert(first)

    assertThat(dao.observeFavorite(first.id).first()).isFalse()
    assertThat(dao.observeFavorites().first()).isEmpty()
    assertThat(dao.observeByFavorites().first()).isEmpty()
  }

  @Test
  fun favoritesRoundTrip() = testDb { db ->
    val dao = dao(db)
    dao.insert(listOf(first, second))

    dao.favorite(first.id, true)

    assertThat(dao.observeFavorite(first.id).first()).isTrue()
    assertThat(dao.observeFavorite(second.id).first()).isFalse()
    assertThat(dao.observeFavorites().first()).isEqualTo(mapOf(first.id to true))
    assertThat(dao.observeByFavorites().first()).containsExactly(first)
  }

  @Test
  fun unfavoritingKeepsTheRowAsFalse() = testDb { db ->
    val dao = dao(db)
    dao.insert(first)

    dao.favorite(first.id, true)
    dao.favorite(first.id, false)

    assertThat(dao.observeFavorite(first.id).first()).isFalse()
    assertThat(dao.observeFavorites().first()).isEqualTo(mapOf(first.id to false))
    assertThat(dao.observeByFavorites().first()).isEmpty()
  }

  @Test
  fun observeFavoriteEmitsAgainWhenItChanges() = testDb { db ->
    val dao = dao(db)
    dao.insert(first)

    dao.observeFavorite(first.id).test {
      assertThat(awaitItem()).isFalse()
      dao.favorite(first.id, true)
      testScheduler.advanceUntilIdle()
      assertThat(expectMostRecentItem()).isTrue()
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun favoritingACardThatIsNotCachedFails_foreignKeysOn_android() = testDb { db ->
    val dao = dao(db)

    assertFailure { dao.favorite("missing", true) }

    assertThat(dao.observeFavorites().first()).isEmpty()
  }

  @Test
  fun favoritingACardThatIsNotCachedIsStored_foreignKeysOff_iosAndDesktop() = testDb(foreignKeys = false) { db ->
    val dao = dao(db)

    dao.favorite("missing", true)

    assertThat(dao.observeFavorites().first()).isEqualTo(mapOf("missing" to true))
    assertThat(dao.observeByFavorites().first()).isEmpty()
  }

  // endregion

  // region Cards of decks and booster packs

  @Test
  fun observeByDeckReturnsFullCardsWithTheirCounts() = testDb { db ->
    val dao = dao(db)
    dao.insert(listOf(first, second))
    db.insertUserData(first.id, count = 4)

    assertThat(dao.observeByDeck("deck").first()).containsExactly(first.stack(4))
    assertThat(dao.observeByDeck("unknown").first()).isEmpty()
  }

  @Test
  fun observeByBoosterPackReturnsFullCardsWithTheirCounts() = testDb { db ->
    val dao = dao(db)
    dao.insert(listOf(first, second))
    db.insertUserData(first.id, count = 4)

    assertThat(dao.observeByBoosterPack("pack").first()).containsExactly(first.stack(4))
    assertThat(dao.observeByBoosterPack("unknown").first()).isEmpty()
  }

  // endregion

  // region Saving a card again

  @Test
  fun reinsertingACardKeepsDecksPacksAndFavorites_foreignKeysOn_android() = testDb { db ->
    assertReinsertKeepsDecksPacksAndFavorites(db)
  }

  @Test
  fun reinsertingACardKeepsDecksPacksAndFavorites_foreignKeysOff_iosAndDesktop() = testDb(foreignKeys = false) { db ->
    assertReinsertKeepsDecksPacksAndFavorites(db)
  }

  private suspend fun TestScope.assertReinsertKeepsDecksPacksAndFavorites(db: DeckBoxDatabase) {
    val dao = dao(db)
    dao.insert(first)
    db.insertUserData(first.id, count = 4)
    dao.favorite(first.id, true)

    val renamed = first.copy(name = "Renamed")
    dao.insert(renamed)

    assertThat(dao.observeByDeck("deck").first()).containsExactly(renamed.stack(4))
    assertThat(dao.observeByBoosterPack("pack").first()).containsExactly(renamed.stack(4))
    assertThat(dao.observeByFavorites().first()).containsExactly(renamed)
  }

  @Test
  fun reinsertingACardRefreshesItsAbilitiesAndAttacks_foreignKeysOn_android() = testDb { db ->
    assertThat(fetchAfterRewording(db)).isEqualTo(reworded)
  }

  @Test
  fun currentBehaviour_reinsertingACardKeepsStaleAbilitiesAndAttacks_foreignKeysOff_iosAndDesktop() =
    testDb(foreignKeys = false) { db ->
      assertThat(fetchAfterRewording(db)).isEqualTo(worded)
    }

  private suspend fun TestScope.fetchAfterRewording(db: DeckBoxDatabase): Card? {
    val dao = dao(db)
    dao.insert(worded)
    dao.insert(reworded)
    return dao.fetch(first.id)
  }

  // endregion

  // region Deleting cards

  @Test
  fun deletingACardThatADeckUsesFails_foreignKeysOn_android() = testDb { db ->
    val dao = dao(db)
    dao.insert(listOf(first, second))
    db.insertUserData(first.id, count = 4)

    assertFailure { dao.delete(first.id) }
    assertFailure { dao.deleteAll() }

    assertThat(dao.fetch(listOf(first.id, second.id))).containsExactlyInAnyOrder(first, second)
  }

  @Test
  fun deletingACardHidesItFromTheDeckButKeepsTheRow_foreignKeysOff_iosAndDesktop() =
    testDb(foreignKeys = false) { db ->
      val dao = dao(db)
      dao.insert(first)
      db.insertUserData(first.id, count = 4)

      dao.delete(first.id)

      assertThat(dao.fetch(first.id)).isNull()
      assertThat(dao.observeByDeck("deck").first()).isEmpty()
      assertThat(db.deckCardJoinQueries.getByDeck("deck").executeAsList())
        .containsExactly(Deck_card_join("deck", first.id, 4))
    }

  @Test
  fun deletingACardDeletesItsCollectionRow_foreignKeysOn_android() = testDb { db ->
    val dao = dao(db)
    dao.insert(first)
    db.collect(first.id)

    dao.delete(first.id)

    assertThat(db.collectionQueries.getByCard(first.id).executeAsOneOrNull()).isNull()
  }

  @Test
  fun deletingACardKeepsItsCollectionRow_foreignKeysOff_iosAndDesktop() = testDb(foreignKeys = false) { db ->
    val dao = dao(db)
    dao.insert(first)
    db.collect(first.id)

    dao.delete(first.id)

    assertThat(db.collectionQueries.getByCard(first.id).executeAsOneOrNull()).isNotNull()
  }

  // endregion

  // region Column encoding

  @Test
  fun currentBehaviour_onlyTheFirstWeaknessKeepsItsType() = testDb { db ->
    val dao = dao(db)
    val weaknesses = listOf(Card.Effect(Type.FIRE, "×2"), Card.Effect(Type.WATER, "×2"))

    dao.insert(first.copy(weaknesses = weaknesses))

    assertThat(dao.fetch(first.id)?.weaknesses)
      .isEqualTo(listOf(Card.Effect(Type.FIRE, "×2"), Card.Effect(Type.UNKNOWN, "×2")))
  }

  @Test
  fun currentBehaviour_ruleTextContainingACommaIsSplit() = testDb { db ->
    val dao = dao(db)

    dao.insert(first.copy(rules = listOf("Discard a card, then draw a card.")))

    assertThat(dao.fetch(first.id)?.rules).isEqualTo(listOf("Discard a card", " then draw a card."))
  }

  // endregion

  private fun TestScope.dao(db: DeckBoxDatabase): CardDao = SqlDelightCardDao(
    database = db,
    dispatcherProvider = asTestDispatcherProvider(),
  )

  private fun DeckBoxDatabase.insertUserData(cardId: String, count: Int) {
    deckQueries.insert(Decks("deck", "Deck", null, null, timestamp, timestamp))
    deckCardJoinQueries.insert(Deck_card_join("deck", cardId, count))
    boosterPackQueries.insert(Booster_packs("pack", "Pack", timestamp, timestamp))
    boosterPackCardJoinQueries.insert(Booster_pack_join("pack", cardId, count))
  }

  private fun DeckBoxDatabase.collect(cardId: String) {
    collectionQueries.incrementCounts(
      cardId = cardId,
      updatedAt = timestamp,
      normalAmount = 1,
      holofoilAmount = 0,
      reverseHolofoilAmount = 0,
      firstEditionNormalAmount = 0,
      firstEditionHolofoilAmount = 0,
    )
  }
}

private val timestamp = LocalDateTime(2024, 1, 1, 0, 0)

private val first = testCard("base1-1")
private val second = testCard("base2-1", expansion = testExpansion("base2"))

private val worded = first.copy(
  abilities = listOf(Card.Ability("Energy Burn", "Old text", "Pokémon Power")),
  attacks = listOf(Card.Attack(listOf(Type.FIRE, Type.COLORLESS), "Fire Spin", "Old text", "100", 2)),
)
private val reworded = first.copy(
  abilities = listOf(Card.Ability("Energy Burn", "New text", "Pokémon Power")),
  attacks = listOf(Card.Attack(listOf(Type.FIRE, Type.COLORLESS), "Fire Spin", "New text", "120", 2)),
)
