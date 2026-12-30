package app.deckbox.db

import app.deckbox.DeckBoxDatabase
import app.deckbox.common.test.db.insertCards
import app.deckbox.common.test.db.testDb
import app.deckbox.common.test.fixtures.testCard
import app.deckbox.sqldelight.Collection
import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isNull
import kotlin.test.Test
import kotlinx.datetime.LocalDateTime

/**
 * KNOWN HAZARD, documented and deliberately not fixed here.
 *
 * `Card.sq` writes with `INSERT OR REPLACE`, which deletes the old card row before it inserts the new
 * one, and `collection.cardId` is `ON DELETE CASCADE`. So with foreign keys enforced, as on production
 * Android, saving a card again wipes the user's collection counts for it.
 *
 * The new schema in `docs/design/0001-multi-game-card-model.md` removes the hazard: user data moves to
 * its own database and writes become upserts. Until then these tests record what happens today.
 */
class CardReinsertTest {

  @Test
  fun knownHazard_reinsertingACardDeletesItsCollectionRow_foreignKeysOn_android() = testDb { db ->
    db.collectAndReinsertCard()

    assertThat(db.collectionQueries.getByCard(CARD_ID).executeAsOneOrNull()).isNull()
  }

  @Test
  fun reinsertingACardKeepsItsCollectionRow_foreignKeysOff_iosAndDesktop() = testDb(foreignKeys = false) { db ->
    db.collectAndReinsertCard()

    assertThat(db.collectionQueries.getByCard(CARD_ID).executeAsOneOrNull()).isEqualTo(collected)
  }

  private fun DeckBoxDatabase.collectAndReinsertCard() {
    insertCards(testCard(CARD_ID))
    collectionQueries.incrementCounts(
      cardId = CARD_ID,
      updatedAt = collected.updatedAt,
      normalAmount = collected.normalCount,
      holofoilAmount = collected.holofoilCount,
      reverseHolofoilAmount = 0,
      firstEditionNormalAmount = 0,
      firstEditionHolofoilAmount = 0,
    )
    assertThat(collectionQueries.getByCard(CARD_ID).executeAsOneOrNull()).isEqualTo(collected)

    insertCards(testCard(CARD_ID))
  }
}

private const val CARD_ID = "base1-4"

private val collected = Collection(
  updatedAt = LocalDateTime(2024, 1, 1, 0, 0),
  normalCount = 2,
  holofoilCount = 1,
  reverseHolofoilCount = 0,
  firstEditionNormalCount = 0,
  firstEditionHolofoilCount = 0,
  cardId = CARD_ID,
)
