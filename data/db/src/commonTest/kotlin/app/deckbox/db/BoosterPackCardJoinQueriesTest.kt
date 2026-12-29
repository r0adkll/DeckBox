package app.deckbox.db

import app.deckbox.DeckBoxDatabase
import app.deckbox.common.test.db.insertCards
import app.deckbox.common.test.db.testDb
import app.deckbox.common.test.fixtures.testCard
import app.deckbox.sqldelight.Booster_pack_join
import app.deckbox.sqldelight.Booster_packs
import app.deckbox.sqldelight.Deck_card_join
import app.deckbox.sqldelight.Decks
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.containsExactlyInAnyOrder
import kotlin.test.Test
import kotlinx.datetime.LocalDateTime

class BoosterPackCardJoinQueriesTest {

  @Test
  fun deleteRemovesOnlyThatCardFromThatPack() = testDb { db ->
    db.insertCards(testCard("base1-1"), testCard("base1-2"))
    db.insertPack("pack")
    db.insertPack("other")
    db.boosterPackCardJoinQueries.insert(Booster_pack_join("pack", "base1-1", 1))
    db.boosterPackCardJoinQueries.insert(Booster_pack_join("pack", "base1-2", 2))
    db.boosterPackCardJoinQueries.insert(Booster_pack_join("other", "base1-1", 3))

    db.boosterPackCardJoinQueries.delete("pack", "base1-1")

    assertThat(db.boosterPackCardJoinQueries.getByBoosterPack("pack").executeAsList())
      .containsExactly(Booster_pack_join("pack", "base1-2", 2))
    assertThat(db.boosterPackCardJoinQueries.getByBoosterPack("other").executeAsList())
      .containsExactly(Booster_pack_join("other", "base1-1", 3))
  }

  @Test
  fun deleteLeavesDeckCardsAlone() = testDb { db ->
    db.insertCards(testCard("base1-1"))
    db.insertPack("same-id")
    db.deckQueries.insert(Decks("same-id", "Deck", null, null, timestamp, timestamp))
    db.boosterPackCardJoinQueries.insert(Booster_pack_join("same-id", "base1-1", 1))
    db.deckCardJoinQueries.insert(Deck_card_join("same-id", "base1-1", 4))

    db.boosterPackCardJoinQueries.delete("same-id", "base1-1")

    assertThat(db.deckCardJoinQueries.getByDeck("same-id").executeAsList())
      .containsExactly(Deck_card_join("same-id", "base1-1", 4))
  }

  @Test
  fun getCardsForBoosterPackReturnsEachCardWithItsCount() = testDb { db ->
    db.insertCards(testCard("base1-1"), testCard("base1-2"))
    db.insertPack("pack")
    db.boosterPackCardJoinQueries.insert(Booster_pack_join("pack", "base1-1", 1))
    db.boosterPackCardJoinQueries.insert(Booster_pack_join("pack", "base1-2", 2))

    val counts = db.boosterPackCardJoinQueries.getCardsForBoosterPack("pack")
      .executeAsList()
      .map { it.id to it.count }

    assertThat(counts).containsExactlyInAnyOrder("base1-1" to 1, "base1-2" to 2)
  }

  private fun DeckBoxDatabase.insertPack(id: String) {
    boosterPackQueries.insert(Booster_packs(id, "Pack", timestamp, timestamp))
  }
}

private val timestamp = LocalDateTime(2024, 1, 1, 0, 0)
