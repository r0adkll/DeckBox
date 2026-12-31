package app.deckbox.decks.impl.db

import app.cash.turbine.test
import app.deckbox.DeckBoxDatabase
import app.deckbox.common.test.coroutines.asTestDispatcherProvider
import app.deckbox.common.test.db.insertCards
import app.deckbox.common.test.db.testDb
import app.deckbox.common.test.fixtures.testCard
import app.deckbox.common.test.time.FakeFatherTime
import app.deckbox.core.cards.stack
import app.deckbox.core.model.Deck
import app.deckbox.core.model.Legalities
import app.deckbox.core.model.Legality
import app.deckbox.decks.impl.ids.DeckIdGenerator
import app.deckbox.sqldelight.Booster_pack_join
import app.deckbox.sqldelight.Booster_packs
import assertk.assertFailure
import assertk.assertThat
import assertk.assertions.containsExactlyInAnyOrder
import assertk.assertions.containsOnly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import kotlin.test.Test
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.datetime.LocalDateTime

class SqlDelightDeckDaoTest {

  private val time = FakeFatherTime(created)

  // region Deck fields

  @Test
  fun editsCreateTheDeckAndRoundTripEveryField() = testDb { db ->
    val dao = dao(db)

    dao.editName("deck", "Haymaker")
    time.now = edited
    dao.editDescription("deck", "Hits hard, hits fast")
    dao.addTag("deck", "retro")
    dao.addTag("deck", "aggro")

    val expected = Deck(
      id = "deck",
      name = "Haymaker",
      description = "Hits hard, hits fast",
      tags = setOf("retro", "aggro"),
      cardImages = emptySet(),
      legalities = allLegal,
      createdAt = created,
      updatedAt = edited,
    )
    assertThat(dao.observe("deck").first()).isEqualTo(expected)
    assertThat(dao.observeAll().first()).isEqualTo(listOf(expected))
  }

  @Test
  fun renamingKeepsTheOtherFieldsAndTheCards() = testDb { db ->
    val dao = dao(db)
    db.insertCards(testCard("base1-1"))
    dao.editName("deck", "Before")
    dao.editDescription("deck", "Description")
    dao.addTag("deck", "tag")
    dao.incrementCard("deck", "base1-1", 2)
    val before = dao.observe("deck").first()

    time.now = edited
    dao.editName("deck", "After")

    assertThat(dao.observe("deck").first()).isEqualTo(before.copy(name = "After", updatedAt = edited))
    assertThat(db.cardsIn("deck")).containsOnly("base1-1" to 2)
  }

  @Test
  fun eachFirstEditCreatesTheDeckWithTheOtherFieldsEmpty() = testDb { db ->
    val dao = dao(db)

    dao.editDescription("described", "Description")
    dao.addTag("tagged", "tag")

    val empty = Deck(id = "", name = "", legalities = allLegal, createdAt = created, updatedAt = created)
    assertThat(dao.observeAll().first()).containsExactlyInAnyOrder(
      empty.copy(id = "described", description = "Description"),
      empty.copy(id = "tagged", tags = setOf("tag")),
    )
  }

  @Test
  fun tagsAreASetAndCanBeRemovedDownToNone() = testDb { db ->
    val dao = dao(db)

    dao.addTag("deck", "a")
    dao.addTag("deck", "b")
    dao.addTag("deck", "a")
    assertThat(dao.observe("deck").first().tags).isEqualTo(setOf("a", "b"))

    dao.removeTag("deck", "a")
    assertThat(dao.observe("deck").first().tags).isEqualTo(setOf("b"))

    dao.removeTag("deck", "b")
    assertThat(dao.observe("deck").first().tags).isEmpty()
  }

  @Test
  fun currentBehaviour_aTagContainingACommaIsSplitIntoTwo() = testDb { db ->
    val dao = dao(db)

    dao.addTag("deck", "fire,water")

    assertThat(dao.observe("deck").first().tags).isEqualTo(setOf("fire", "water"))
  }

  @Test
  fun observeEmitsAgainWhenACardIsAdded() = testDb { db ->
    val dao = dao(db)
    db.insertCards(testCard("base1-1"))
    dao.editName("deck", "Deck")

    dao.observe("deck").test {
      assertThat(awaitItem().cardImages).isEmpty()
      dao.incrementCard("deck", "base1-1", 1)
      testScheduler.advanceUntilIdle()
      assertThat(expectMostRecentItem().cardImages).isEqualTo(setOf("base1-1-small"))
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun observingAnUnknownDeckWaitsUntilItExists() = testDb { db ->
    val dao = dao(db)

    dao.observe("deck").test {
      testScheduler.advanceUntilIdle()
      expectNoEvents()
      dao.editName("deck", "Deck")
      assertThat(awaitItem().name).isEqualTo("Deck")
      cancelAndIgnoreRemainingEvents()
    }
  }

  // endregion

  // region Images and legality derived from cards

  @Test
  fun deckIsLegalOnlyWhereEveryCardIsLegal() = testDb { db ->
    val dao = dao(db)
    db.insertCards(
      testCard("base1-1", legalities = allLegal),
      testCard("base1-2", legalities = Legalities(Legality.LEGAL, Legality.ILLEGAL, Legality.BANNED)),
    )

    dao.incrementCard("deck", "base1-1", 1)
    assertThat(dao.observe("deck").first().legalities).isEqualTo(allLegal)

    dao.incrementCard("deck", "base1-2", 1)
    val deck = dao.observe("deck").first()
    assertThat(deck.legalities).isEqualTo(Legalities(Legality.LEGAL, Legality.ILLEGAL, Legality.ILLEGAL))
    assertThat(deck.cardImages).isEqualTo(setOf("base1-1-small", "base1-2-small"))
    assertThat(dao.observeAll().first()).isEqualTo(listOf(deck))
  }

  @Test
  fun currentBehaviour_aCardWithNoLegalityForAFormatCountsAsLegalInIt() = testDb { db ->
    val dao = dao(db)
    db.insertCards(testCard("base1-1", legalities = Legalities(unlimited = Legality.LEGAL)))

    dao.incrementCard("deck", "base1-1", 1)

    assertThat(dao.observe("deck").first().legalities).isEqualTo(allLegal)
  }

  // endregion

  // region Deck cards

  @Test
  fun incrementAccumulatesPerDeckAndCard() = testDb { db ->
    val dao = dao(db)
    db.insertCards(testCard("base1-1"), testCard("base1-2"))

    dao.incrementCard("deck", "base1-1", 1)
    time.now = edited
    dao.incrementCard("deck", "base1-1", 2)
    dao.incrementCard("deck", "base1-2", 4)
    dao.incrementCard("other", "base1-1", 1)

    assertThat(db.cardsIn("deck")).containsOnly("base1-1" to 3, "base1-2" to 4)
    assertThat(db.cardsIn("other")).containsOnly("base1-1" to 1)
    val deck = dao.observe("deck").first()
    assertThat(deck.createdAt).isEqualTo(created)
    assertThat(deck.updatedAt).isEqualTo(edited)
  }

  @Test
  fun decrementLowersTheCountAndRemovesTheCardAtZeroOrBelow() = testDb { db ->
    val dao = dao(db)
    db.insertCards(testCard("base1-1"), testCard("base1-2"))
    dao.incrementCard("deck", "base1-1", 3)
    dao.incrementCard("deck", "base1-2", 1)

    dao.decrementCard("deck", "base1-1", 1)
    assertThat(db.cardsIn("deck")).containsOnly("base1-1" to 2, "base1-2" to 1)

    dao.decrementCard("deck", "base1-1", 2)
    dao.decrementCard("deck", "base1-2", 5)
    assertThat(db.cardsIn("deck")).isEmpty()
    assertThat(dao.observe("deck").first().id).isEqualTo("deck")
  }

  @Test
  fun currentBehaviour_decrementingInAnUnknownDeckCreatesAnEmptyDeck() = testDb { db ->
    val dao = dao(db)
    db.insertCards(testCard("base1-1"))

    dao.decrementCard("deck", "base1-1", 1)

    assertThat(dao.observeAll().first().map { it.id }).isEqualTo(listOf("deck"))
    assertThat(db.cardsIn("deck")).isEmpty()
  }

  @Test
  fun removeCardDropsTheWholeStackFromThatDeckOnly() = testDb { db ->
    val dao = dao(db)
    db.insertCards(testCard("base1-1"), testCard("base1-2"))
    dao.incrementCard("deck", "base1-1", 4)
    dao.incrementCard("deck", "base1-2", 1)
    dao.incrementCard("other", "base1-1", 2)

    dao.removeCard("deck", "base1-1")

    assertThat(db.cardsIn("deck")).containsOnly("base1-2" to 1)
    assertThat(db.cardsIn("other")).containsOnly("base1-1" to 2)
  }

  @Test
  fun currentBehaviour_removeCardDoesNotTouchUpdatedAt() = testDb { db ->
    val dao = dao(db)
    db.insertCards(testCard("base1-1"))
    dao.incrementCard("deck", "base1-1", 1)

    time.now = edited
    dao.removeCard("deck", "base1-1")

    assertThat(dao.observe("deck").first().updatedAt).isEqualTo(created)
  }

  @Test
  fun addingACardThatIsNotCachedFailsAndSavesNothing_foreignKeysOn_android() = testDb { db ->
    val dao = dao(db)

    assertFailure { dao.incrementCard("deck", "missing", 1) }

    assertThat(dao.observeAll().first()).isEmpty()
    assertThat(db.cardsIn("deck")).isEmpty()
  }

  @Test
  fun addingACardThatIsNotCachedStoresAnOrphan_foreignKeysOff_iosAndDesktop() = testDb(foreignKeys = false) { db ->
    val dao = dao(db)

    dao.incrementCard("deck", "missing", 1)

    assertThat(db.cardsIn("deck")).containsOnly("missing" to 1)
    assertThat(db.deckCardJoinQueries.getCardsForDeck("deck").executeAsList()).isEmpty()
    assertThat(dao.observe("deck").first().cardImages).isEmpty()
  }

  // endregion

  // region Booster packs

  @Test
  fun addBoosterPackMergesItsCountsIntoTheDeck() = testDb { db ->
    val dao = dao(db)
    db.insertCards(testCard("base1-1"), testCard("base1-2"))
    db.insertPack("pack", "base1-1" to 1, "base1-2" to 2)
    dao.incrementCard("deck", "base1-1", 3)

    dao.addBoosterPack("deck", "pack")

    assertThat(db.cardsIn("deck")).containsOnly("base1-1" to 4, "base1-2" to 2)
    assertThat(db.boosterPackCardJoinQueries.getByBoosterPack("pack").executeAsList()).containsExactlyInAnyOrder(
      Booster_pack_join("pack", "base1-1", 1),
      Booster_pack_join("pack", "base1-2", 2),
    )
  }

  @Test
  fun addingAnEmptyOrUnknownBoosterPackDoesNothing() = testDb { db ->
    val dao = dao(db)
    db.insertPack("empty")

    dao.addBoosterPack("deck", "empty")
    dao.addBoosterPack("deck", "unknown")

    assertThat(dao.observeAll().first()).isEmpty()
  }

  // endregion

  // region Delete, duplicate and import

  @Test
  fun deletingADeckDeletesItsCards_foreignKeysOn_android() = testDb { db ->
    val dao = daoWithTwoDecks(db)

    dao.delete("deck")

    assertThat(dao.observeAll().first().map { it.id }).isEqualTo(listOf("other"))
    assertThat(db.cardsIn("deck")).isEmpty()
    assertThat(db.cardsIn("other")).containsOnly("base1-1" to 1)
  }

  @Test
  fun deletingADeckLeavesItsCardsOrphaned_foreignKeysOff_iosAndDesktop() = testDb(foreignKeys = false) { db ->
    val dao = daoWithTwoDecks(db)

    dao.delete("deck")

    assertThat(dao.observeAll().first().map { it.id }).isEqualTo(listOf("other"))
    assertThat(db.cardsIn("deck")).containsOnly("base1-1" to 2)
    assertThat(db.cardsIn("other")).containsOnly("base1-1" to 1)
  }

  @Test
  fun duplicateCopiesFieldsAndCardsUnderANewIdAndTimestamps() = testDb { db ->
    val dao = dao(db, newId = "copy")
    db.insertCards(testCard("base1-1"), testCard("base1-2"))
    dao.editName("deck", "Deck")
    dao.editDescription("deck", "Description")
    dao.addTag("deck", "tag")
    dao.incrementCard("deck", "base1-1", 2)
    dao.incrementCard("deck", "base1-2", 3)
    val original = dao.observe("deck").first()

    time.now = edited
    val copyId = dao.duplicate("deck")

    assertThat(copyId).isEqualTo("copy")
    assertThat(dao.observe("copy").first())
      .isEqualTo(original.copy(id = "copy", createdAt = edited, updatedAt = edited))
    assertThat(db.cardsIn("copy")).containsOnly("base1-1" to 2, "base1-2" to 3)
    assertThat(dao.observe("deck").first()).isEqualTo(original)
    assertThat(db.cardsIn("deck")).containsOnly("base1-1" to 2, "base1-2" to 3)
  }

  @Test
  fun duplicatingAnUnknownDeckFails() = testDb { db ->
    val dao = dao(db)

    assertFailure { dao.duplicate("deck") }

    assertThat(dao.observeAll().first()).isEmpty()
  }

  @Test
  fun importCreatesTheDeckWithItsCards() = testDb { db ->
    val dao = dao(db)
    val cards = listOf(testCard("base1-1"), testCard("base1-2"))
    db.insertCards(*cards.toTypedArray())

    dao.import("deck", "Imported", listOf(cards[0].stack(4), cards[1].stack(1)))

    assertThat(dao.observe("deck").first()).isEqualTo(
      Deck(
        id = "deck",
        name = "Imported",
        cardImages = setOf("base1-1-small", "base1-2-small"),
        legalities = allLegal,
        createdAt = created,
        updatedAt = created,
      ),
    )
    assertThat(db.cardsIn("deck")).containsOnly("base1-1" to 4, "base1-2" to 1)
  }

  @Test
  fun currentBehaviour_importingTwoStacksOfTheSameCardFailsAndSavesNothing() = testDb { db ->
    val dao = dao(db)
    val card = testCard("base1-1")
    db.insertCards(card)

    assertFailure { dao.import("deck", "Imported", listOf(card.stack(1), card.stack(2))) }

    assertThat(dao.observeAll().first()).isEmpty()
    assertThat(db.cardsIn("deck")).isEmpty()
  }

  @Test
  fun importingACardThatIsNotCachedFailsAndSavesNothing_foreignKeysOn_android() = testDb { db ->
    val dao = dao(db)
    val card = testCard("base1-1")
    db.insertCards(card)

    assertFailure { dao.import("deck", "Imported", listOf(card.stack(1), testCard("missing").stack(1))) }

    assertThat(dao.observeAll().first()).isEmpty()
    assertThat(db.cardsIn("deck")).isEmpty()
  }

  @Test
  fun importingACardThatIsNotCachedStoresAnOrphan_foreignKeysOff_iosAndDesktop() = testDb(foreignKeys = false) { db ->
    val dao = dao(db)
    val card = testCard("base1-1")
    db.insertCards(card)

    dao.import("deck", "Imported", listOf(card.stack(1), testCard("missing").stack(1)))

    assertThat(db.cardsIn("deck")).containsOnly("base1-1" to 1, "missing" to 1)
    assertThat(dao.observe("deck").first().cardImages).isEqualTo(setOf("base1-1-small"))
  }

  // endregion

  private fun TestScope.dao(db: DeckBoxDatabase, newId: String = "generated"): DeckDao = SqlDelightDeckDao(
    database = db,
    deckIdGenerator = object : DeckIdGenerator {
      override fun generate(): String = newId
    },
    fatherTime = time,
    dispatcherProvider = asTestDispatcherProvider(),
  )

  private suspend fun TestScope.daoWithTwoDecks(db: DeckBoxDatabase): DeckDao = dao(db).apply {
    db.insertCards(testCard("base1-1"))
    incrementCard("deck", "base1-1", 2)
    incrementCard("other", "base1-1", 1)
  }

  private fun DeckBoxDatabase.cardsIn(deckId: String): Map<String, Int> =
    deckCardJoinQueries.getByDeck(deckId).executeAsList().associate { it.cardId to it.count }

  private fun DeckBoxDatabase.insertPack(id: String, vararg cards: Pair<String, Int>) {
    boosterPackQueries.insert(Booster_packs(id, null, created, created))
    cards.forEach { (cardId, count) ->
      boosterPackCardJoinQueries.insert(Booster_pack_join(id, cardId, count))
    }
  }
}

private val created = LocalDateTime(2024, 1, 1, 12, 30)
private val edited = LocalDateTime(2024, 2, 3, 4, 5, 6)
private val allLegal = Legalities(Legality.LEGAL, Legality.LEGAL, Legality.LEGAL)
