package app.deckbox.db.user

import app.deckbox.core.games.Game
import assertk.assertFailure
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isTrue
import kotlin.test.Test

/** Design 0001, section 5.4, rule 2, and section 5.5, "Re-adding revives". */
class UpsertTest : UserDatabaseTestCase() {

  @Test
  fun deckRoundTripsWithEveryFieldChanged() = testUserDb { db ->
    db.deckQueries.upsert(testDeck())
    assertThat(db.deckQueries.selectById("deck").executeAsOne()).isEqualTo(testDeck())

    val changed = Decks(
      id = "deck",
      game = Game.Lorcana,
      name = null,
      description = "text",
      tags = emptySet(),
      format = null,
      created_at = T1,
      updated_at = T2,
      deleted_at = null,
    )
    db.deckQueries.upsert(changed)
    assertThat(db.deckQueries.selectAll().executeAsList()).containsExactly(changed)

    db.deckQueries.upsert(changed.copy(deleted_at = T2))
    assertThat(db.deckQueries.selectAll().executeAsList()).isEmpty()
  }

  @Test
  fun packRoundTripsWithEveryFieldChanged() = testUserDb { db ->
    db.boosterPackQueries.upsert(testPack())
    assertThat(db.boosterPackQueries.selectById("pack").executeAsOne()).isEqualTo(testPack())

    val changed = Booster_packs("pack", Game.Lorcana, null, created_at = T1, updated_at = T2, deleted_at = null)
    db.boosterPackQueries.upsert(changed)
    assertThat(db.boosterPackQueries.selectAll().executeAsList()).containsExactly(changed)

    db.boosterPackQueries.upsert(changed.copy(deleted_at = T2))
    assertThat(db.boosterPackQueries.selectAll().executeAsList()).isEmpty()
  }

  @Test
  fun upsertingADeckKeepsItsCards() = testUserDb { db ->
    db.seed()
    db.deckCardQueries.upsert(testDeckCard(Charizard))

    db.deckQueries.upsert(testDeck().copy(name = "Renamed"))

    assertThat(db.deckCardQueries.selectByDeck("deck").executeAsList()).containsExactly(testDeckCard(Charizard))
  }

  @Test
  fun deckCardUpsertSetsTheCountAndKeepsItsIdentity() = testUserDb { db ->
    db.seed()
    db.deckCardQueries.upsert(testDeckCard(Charizard))
    db.deckCardQueries.upsert(testDeckCard(Charizard, count = 3, id = "other", now = T1))

    assertThat(db.deckCardQueries.selectByDeck("deck").executeAsList())
      .containsExactly(testDeckCard(Charizard, count = 3).copy(updated_at = T1))
  }

  @Test
  fun aCardCanBeOnTwoBoards() = testUserDb { db ->
    db.seed()
    db.deckCardQueries.add(testDeckCard(Charizard, id = "a"))
    db.deckCardQueries.add(testDeckCard(Charizard, id = "b", board = "sideboard"))

    assertThat(db.deckCardQueries.selectByDeck("deck").executeAsList().map { it.board })
      .containsExactly("main", "sideboard")
  }

  @Test
  fun addingADeckCardAddsToTheCount_andAfterADeleteRevivesIt() = testUserDb { db ->
    db.seed()
    db.deckCardQueries.add(testDeckCard(Charizard, count = 2))
    db.deckCardQueries.add(testDeckCard(Charizard, count = 1, id = "other", now = T1))
    assertThat(db.deckCardQueries.selectByDeck("deck").executeAsOne().count).isEqualTo(3)

    db.deckCardQueries.softDelete(now = T1, deck_id = "deck", card_key = Charizard.key, board = "main")
    assertThat(db.deckCardQueries.selectByDeck("deck").executeAsList()).isEmpty()

    db.deckCardQueries.add(testDeckCard(Charizard, count = 1, id = "third", now = T2))
    assertThat(db.deckCardQueries.selectByDeck("deck").executeAsList())
      .containsExactly(testDeckCard(Charizard, count = 1).copy(updated_at = T2))
  }

  @Test
  fun packCardUpsertSetsTheCountAndKeepsItsIdentity() = testUserDb { db ->
    db.seed()
    db.boosterPackCardQueries.upsert(testPackCard(Charizard))
    db.boosterPackCardQueries.upsert(testPackCard(Charizard, count = 3, id = "other", now = T1))

    assertThat(db.boosterPackCardQueries.selectByBoosterPack("pack").executeAsList())
      .containsExactly(testPackCard(Charizard, count = 3).copy(updated_at = T1))
  }

  @Test
  fun addingAPackCardAddsToTheCount_andAfterADeleteRevivesIt() = testUserDb { db ->
    db.seed()
    db.boosterPackCardQueries.add(testPackCard(Charizard, count = 2))
    db.boosterPackCardQueries.add(testPackCard(Charizard, count = 1, id = "other", now = T1))
    assertThat(db.boosterPackCardQueries.selectByBoosterPack("pack").executeAsOne().count).isEqualTo(3)

    db.boosterPackCardQueries.softDelete(now = T1, booster_pack_id = "pack", card_key = Charizard.key)
    assertThat(db.boosterPackCardQueries.selectByBoosterPack("pack").executeAsList()).isEmpty()

    db.boosterPackCardQueries.add(testPackCard(Charizard, count = 1, id = "third", now = T2))
    assertThat(db.boosterPackCardQueries.selectByBoosterPack("pack").executeAsList())
      .containsExactly(testPackCard(Charizard, count = 1).copy(updated_at = T2))
  }

  @Test
  fun collectionEntryUpsertSetsTheCountAndKeepsItsIdentity() = testUserDb { db ->
    db.seed()
    db.collectionEntryQueries.upsert(testEntry(Charizard))
    db.collectionEntryQueries.upsert(testEntry(Charizard, count = 3, id = "other", now = T1))

    assertThat(db.collectionEntryQueries.selectAll().executeAsList())
      .containsExactly(testEntry(Charizard, count = 3).copy(updated_at = T1))
  }

  @Test
  fun addingACollectionEntryAfterADeleteRevivesIt() = testUserDb { db ->
    db.seed()
    db.collectionEntryQueries.add(testEntry(Charizard, count = 2))
    db.collectionEntryQueries.softDelete(now = T1, id = "entry")
    assertThat(db.collectionEntryQueries.selectAll().executeAsList()).isEmpty()

    db.collectionEntryQueries.add(testEntry(Charizard, count = 1, id = "other", now = T2))
    assertThat(db.collectionEntryQueries.selectAll().executeAsList())
      .containsExactly(testEntry(Charizard, count = 1).copy(updated_at = T2))
  }

  @Test
  fun addingAFavoriteAfterADeleteRevivesIt() = testUserDb { db ->
    db.seed()
    db.favoriteQueries.upsert(testFavorite(Charizard))
    assertThat(db.favoriteQueries.isFavorite(Charizard.key).executeAsOne()).isTrue()

    db.favoriteQueries.softDelete(now = T1, card_key = Charizard.key)
    assertThat(db.favoriteQueries.isFavorite(Charizard.key).executeAsOne()).isFalse()
    assertThat(db.favoriteQueries.selectAll().executeAsList()).isEmpty()

    db.favoriteQueries.upsert(testFavorite(Charizard, now = T2))
    assertThat(db.favoriteQueries.selectAll().executeAsList())
      .containsExactly(testFavorite(Charizard).copy(updated_at = T2))
  }

  @Test
  fun theCardsOfADeletedDeckOrPackAreNotReturned() = testUserDb { db ->
    db.seed()
    db.deckCardQueries.add(testDeckCard(Charizard))
    db.boosterPackCardQueries.add(testPackCard(Charizard))

    db.deckQueries.softDelete(now = T1, id = "deck")
    db.boosterPackQueries.softDelete(now = T1, id = "pack")

    assertThat(db.deckCardQueries.selectByDeck("deck").executeAsList()).isEmpty()
    assertThat(db.boosterPackCardQueries.selectByBoosterPack("pack").executeAsList()).isEmpty()
  }

  @Test
  fun deletingADeckOrPackDeletesItsCards() = testUserDb { db ->
    db.seed()
    db.deckCardQueries.add(testDeckCard(Charizard))
    db.boosterPackCardQueries.add(testPackCard(Charizard))

    db.deckQueries.softDelete(now = T1, id = "deck")
    db.deckQueries.purge()
    db.boosterPackQueries.softDelete(now = T1, id = "pack")
    db.boosterPackQueries.purge()

    // With the parents back, rows that had survived would be returned
    db.deckQueries.upsert(testDeck())
    db.boosterPackQueries.upsert(testPack())
    assertThat(db.deckCardQueries.selectByDeck("deck").executeAsList()).isEmpty()
    assertThat(db.boosterPackCardQueries.selectByBoosterPack("pack").executeAsList()).isEmpty()
  }

  @Test
  fun aRowForACardWithoutASnapshotIsRefused() = testUserDb { db ->
    db.deckQueries.upsert(testDeck())

    assertFailure { db.deckCardQueries.add(testDeckCard(Charizard)) }
    assertFailure { db.favoriteQueries.upsert(testFavorite(Charizard)) }
  }

  private fun UserDatabase.seed() {
    ensureSnapshot(Charizard, T0)
    deckQueries.upsert(testDeck())
    boosterPackQueries.upsert(testPack())
  }
}
