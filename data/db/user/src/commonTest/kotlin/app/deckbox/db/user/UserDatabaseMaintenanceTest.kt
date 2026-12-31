package app.deckbox.db.user

import app.deckbox.common.test.coroutines.asTestDispatcherProvider
import app.deckbox.core.cards.Card
import assertk.assertFailure
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.containsExactlyInAnyOrder
import assertk.assertions.isEmpty
import assertk.assertions.isFalse
import assertk.assertions.isNotNull
import assertk.assertions.isTrue
import kotlin.test.Test
import kotlinx.coroutines.test.TestScope

/** Design 0001, sections 5.2 and 5.5. */
class UserDatabaseMaintenanceTest : UserDatabaseTestCase() {

  private val decked = testCard("base1-1", "Decked")
  private val packed = testCard("base1-2", "Packed")
  private val collected = testCard("base1-3", "Collected")
  private val favorite = testCard("base1-6", "Favorite")
  private val unreferenced = testCard("base1-7", "Unreferenced")
  private val cards = listOf(decked, packed, collected, favorite, unreferenced)

  @Test
  fun aReferencedSnapshotIsKeptAndTheRestAreRemoved() = testUserDb { db ->
    db.seed()

    assertThat(maintenance(db).run()).isTrue()

    assertThat(db.snapshots()).containsExactlyInAnyOrder(decked, packed, collected, favorite)
  }

  @Test
  fun deletingAReferencedSnapshotIsRefused() = testDriver { driver ->
    val db = createUserDatabase(driver)
    db.seed()

    listOf(decked, packed, collected, favorite).forEach { card ->
      assertFailure {
        driver.execute(null, "DELETE FROM user_cards WHERE card_key = '${card.key.value}'", 0)
      }
    }
    assertThat(db.snapshots()).containsExactlyInAnyOrder(*cards.toTypedArray())
  }

  @Test
  fun softDeletedRowsArePurgedWithTheirSnapshots() = testUserDb { db ->
    db.seed()
    db.deckQueries.softDelete(now = T1, id = "deck")
    db.boosterPackQueries.softDelete(now = T1, id = "pack")
    db.collectionEntryQueries.softDelete(now = T1, id = "entry")

    maintenance(db).run()

    assertThat(db.snapshots()).containsExactly(favorite)
  }

  @Test
  fun aSnapshotHeldOnlyByASoftDeletedRowIsKeptUntilTheRowIsPurged() = testUserDb { db ->
    db.seed()
    db.favoriteQueries.softDelete(now = T1, card_key = favorite.key)

    db.userCardQueries.deleteUnreferenced()
    assertThat(db.snapshots()).containsExactlyInAnyOrder(decked, packed, collected, favorite)

    maintenance(db).run()
    assertThat(db.snapshots()).containsExactlyInAnyOrder(decked, packed, collected)
  }

  @Test
  fun nothingIsRemovedWhileAnEraseIsPending() = testUserDb { db ->
    db.seed()
    db.favoriteQueries.softDelete(now = T1, card_key = favorite.key)
    db.pendingEraseQueries.insert()
    val maintenance = maintenance(db)

    assertThat(maintenance.run()).isFalse()
    assertThat(db.snapshots()).containsExactlyInAnyOrder(*cards.toTypedArray())
    assertThat(db.pendingEraseQueries.select().executeAsOneOrNull()).isNotNull().isFalse()

    db.pendingEraseQueries.clear()
    assertThat(maintenance.run()).isTrue()
    assertThat(db.snapshots()).containsExactlyInAnyOrder(decked, packed, collected)
  }

  @Test
  fun thePendingEraseHasOneRow() = testUserDb { db ->
    db.pendingEraseQueries.insert()
    assertFailure { db.pendingEraseQueries.insert() }

    db.pendingEraseQueries.setResumed()
    assertThat(db.pendingEraseQueries.select().executeAsList()).containsExactly(true)
  }

  @Test
  fun itRunsOncePerAppStart() = testUserDb { db ->
    val maintenance = maintenance(db)
    maintenance.run()
    db.seed()

    assertThat(maintenance.run()).isFalse()

    assertThat(db.snapshots()).containsExactlyInAnyOrder(*cards.toTypedArray())
  }

  @Test
  fun anEmptyDatabaseStaysEmpty() = testUserDb { db ->
    maintenance(db).run()

    assertThat(db.snapshots()).isEmpty()
  }

  private fun TestScope.maintenance(db: UserDatabase) =
    UserDatabaseMaintenance(QueueingUserDatabaseWriter(db, asTestDispatcherProvider()))

  private fun UserDatabase.seed() {
    cards.forEach { ensureSnapshot(it, T0) }
    deckQueries.upsert(testDeck())
    deckCardQueries.add(testDeckCard(decked))
    boosterPackQueries.upsert(testPack())
    boosterPackCardQueries.add(testPackCard(packed))
    collectionEntryQueries.add(testEntry(collected))
    favoriteQueries.upsert(testFavorite(favorite))
  }

  private fun UserDatabase.snapshots(): List<Card> =
    userCardQueries.selectByKeys(cards.map { it.key }).executeAsList().map { it.toCard() }
}
