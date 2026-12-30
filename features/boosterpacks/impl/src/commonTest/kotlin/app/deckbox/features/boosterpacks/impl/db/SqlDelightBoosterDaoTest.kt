package app.deckbox.features.boosterpacks.impl.db

import app.cash.turbine.test
import app.deckbox.DeckBoxDatabase
import app.deckbox.common.test.coroutines.asTestDispatcherProvider
import app.deckbox.common.test.db.insertCards
import app.deckbox.common.test.db.testDb
import app.deckbox.common.test.fixtures.testCard
import app.deckbox.common.test.time.FakeFatherTime
import app.deckbox.core.model.BoosterPack
import app.deckbox.core.model.Legalities
import app.deckbox.core.model.Legality
import app.deckbox.features.boosterpacks.impl.ids.BoosterPackIdGenerator
import assertk.assertFailure
import assertk.assertThat
import assertk.assertions.containsExactlyInAnyOrder
import assertk.assertions.containsOnly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isNull
import kotlin.test.Test
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.datetime.LocalDateTime

class SqlDelightBoosterDaoTest {

  private val time = FakeFatherTime(created)

  @Test
  fun editNameCreatesThePackThenRenamesIt() = testDb { db ->
    val dao = dao(db)

    dao.editName("pack", "Before")
    time.now = edited
    dao.editName("pack", "After")

    val expected = BoosterPack(
      id = "pack",
      name = "After",
      legalities = null,
      cardImages = emptyList(),
      updatedAt = edited,
      createdAt = created,
    )
    assertThat(dao.observe("pack").first()).isEqualTo(expected)
    assertThat(dao.observeAll().first()).isEqualTo(listOf(expected))
  }

  @Test
  fun incrementCreatesTheUnnamedPackAndAccumulatesPerPackAndCard() = testDb { db ->
    val dao = dao(db)
    db.insertCards(testCard("base1-1"), testCard("base1-2"))

    dao.incrementCard("pack", "base1-1", 1)
    time.now = edited
    dao.incrementCard("pack", "base1-1", 2)
    dao.incrementCard("pack", "base1-2", 1)
    dao.incrementCard("other", "base1-1", 1)

    assertThat(db.cardsIn("pack")).containsOnly("base1-1" to 3, "base1-2" to 1)
    assertThat(db.cardsIn("other")).containsOnly("base1-1" to 1)
    val pack = dao.observe("pack").first()
    assertThat(pack.name).isNull()
    assertThat(pack.createdAt).isEqualTo(created)
    assertThat(pack.updatedAt).isEqualTo(edited)
    assertThat(pack.cardImages).containsExactlyInAnyOrder("base1-1-small", "base1-2-small")
  }

  @Test
  fun decrementLowersTheCountAndRemovesTheCardAtZeroOrBelow() = testDb { db ->
    val dao = dao(db)
    db.insertCards(testCard("base1-1"), testCard("base1-2"))
    dao.incrementCard("pack", "base1-1", 3)
    dao.incrementCard("pack", "base1-2", 1)

    dao.decrementCard("pack", "base1-1", 1)
    assertThat(db.cardsIn("pack")).containsOnly("base1-1" to 2, "base1-2" to 1)

    dao.decrementCard("pack", "base1-1", 2)
    dao.decrementCard("pack", "base1-2", 5)
    assertThat(db.cardsIn("pack")).isEmpty()
    assertThat(dao.observe("pack").first().id).isEqualTo("pack")
  }

  @Test
  fun currentBehaviour_decrementingInAnUnknownPackCreatesAnEmptyPack() = testDb { db ->
    val dao = dao(db)
    db.insertCards(testCard("base1-1"))

    dao.decrementCard("pack", "base1-1", 1)

    assertThat(dao.observeAll().first().map { it.id }).isEqualTo(listOf("pack"))
    assertThat(db.cardsIn("pack")).isEmpty()
  }

  @Test
  fun currentBehaviour_legalitiesAreNeverRead() = testDb { db ->
    val dao = dao(db)
    val legal = Legalities(Legality.LEGAL, Legality.LEGAL, Legality.LEGAL)
    db.insertCards(testCard("base1-1", legalities = legal))

    dao.incrementCard("pack", "base1-1", 1)

    assertThat(dao.observe("pack").first().legalities).isNull()
    assertThat(dao.observeAll().first().single().legalities).isNull()
  }

  @Test
  fun observeEmitsAgainWhenACardIsAdded() = testDb { db ->
    val dao = dao(db)
    db.insertCards(testCard("base1-1"))
    dao.editName("pack", "Pack")

    dao.observe("pack").test {
      assertThat(awaitItem().cardImages).isEmpty()
      dao.incrementCard("pack", "base1-1", 1)
      testScheduler.advanceUntilIdle()
      assertThat(expectMostRecentItem().cardImages).isEqualTo(listOf("base1-1-small"))
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun currentBehaviour_observingAnUnknownPackFails() = testDb { db ->
    assertFailure { dao(db).observe("pack").first() }
  }

  @Test
  fun currentBehaviour_deletingAPackFailsItsActiveObservers() = testDb { db ->
    val dao = dao(db)
    dao.editName("pack", "Pack")

    dao.observe("pack").test {
      awaitItem()
      dao.delete("pack")
      awaitError()
    }
  }

  @Test
  fun addingACardThatIsNotCachedFailsAndSavesNothing_foreignKeysOn_android() = testDb { db ->
    val dao = dao(db)

    assertFailure { dao.incrementCard("pack", "missing", 1) }

    assertThat(dao.observeAll().first()).isEmpty()
    assertThat(db.cardsIn("pack")).isEmpty()
  }

  @Test
  fun addingACardThatIsNotCachedStoresAnOrphan_foreignKeysOff_iosAndDesktop() = testDb(foreignKeys = false) { db ->
    val dao = dao(db)

    dao.incrementCard("pack", "missing", 1)

    assertThat(db.cardsIn("pack")).containsOnly("missing" to 1)
    assertThat(db.boosterPackCardJoinQueries.getCardsForBoosterPack("pack").executeAsList()).isEmpty()
    assertThat(dao.observe("pack").first().cardImages).isEmpty()
  }

  @Test
  fun deletingAPackDeletesItsCards_foreignKeysOn_android() = testDb { db ->
    val dao = daoWithTwoPacks(db)

    dao.delete("pack")

    assertThat(dao.observeAll().first().map { it.id }).isEqualTo(listOf("other"))
    assertThat(db.cardsIn("pack")).isEmpty()
    assertThat(db.cardsIn("other")).containsOnly("base1-1" to 1)
  }

  @Test
  fun deletingAPackLeavesItsCardsOrphaned_foreignKeysOff_iosAndDesktop() = testDb(foreignKeys = false) { db ->
    val dao = daoWithTwoPacks(db)

    dao.delete("pack")

    assertThat(dao.observeAll().first().map { it.id }).isEqualTo(listOf("other"))
    assertThat(db.cardsIn("pack")).containsOnly("base1-1" to 2)
    assertThat(db.cardsIn("other")).containsOnly("base1-1" to 1)
  }

  @Test
  fun duplicateCopiesNameAndCardsUnderANewIdAndTimestamps() = testDb { db ->
    val dao = dao(db, newId = "copy")
    db.insertCards(testCard("base1-1"))
    dao.editName("pack", "Pack")
    dao.incrementCard("pack", "base1-1", 2)
    val original = dao.observe("pack").first()

    time.now = edited
    val copyId = dao.duplicate("pack")

    assertThat(copyId).isEqualTo("copy")
    assertThat(dao.observe("copy").first())
      .isEqualTo(original.copy(id = "copy", createdAt = edited, updatedAt = edited))
    assertThat(db.cardsIn("copy")).containsOnly("base1-1" to 2)
    assertThat(dao.observe("pack").first()).isEqualTo(original)
    assertThat(db.cardsIn("pack")).containsOnly("base1-1" to 2)
  }

  @Test
  fun duplicatingAnUnknownPackFails() = testDb { db ->
    val dao = dao(db)

    assertFailure { dao.duplicate("pack") }

    assertThat(dao.observeAll().first()).isEmpty()
  }

  private fun TestScope.dao(db: DeckBoxDatabase, newId: String = "generated"): BoosterDao = SqlDelightBoosterDao(
    database = db,
    boosterPackIdGenerator = object : BoosterPackIdGenerator {
      override fun generate(): String = newId
    },
    fatherTime = time,
    dispatcherProvider = asTestDispatcherProvider(),
  )

  private suspend fun TestScope.daoWithTwoPacks(db: DeckBoxDatabase): BoosterDao = dao(db).apply {
    db.insertCards(testCard("base1-1"))
    incrementCard("pack", "base1-1", 2)
    incrementCard("other", "base1-1", 1)
  }

  private fun DeckBoxDatabase.cardsIn(packId: String): Map<String, Int> =
    boosterPackCardJoinQueries.getByBoosterPack(packId).executeAsList().associate { it.cardId to it.count }
}

private val created = LocalDateTime(2024, 1, 1, 12, 30)
private val edited = LocalDateTime(2024, 2, 3, 4, 5, 6)
