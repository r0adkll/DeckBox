package app.deckbox.features.collection.impl.db

import app.cash.turbine.test
import app.deckbox.DeckBoxDatabase
import app.deckbox.common.test.coroutines.asTestDispatcherProvider
import app.deckbox.common.test.db.insertCards
import app.deckbox.common.test.db.testDb
import app.deckbox.common.test.fixtures.testCard
import app.deckbox.common.test.fixtures.testExpansion
import app.deckbox.common.test.time.FakeFatherTime
import app.deckbox.core.model.Collection
import app.deckbox.core.model.CollectionCount
import assertk.assertFailure
import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isNotNull
import assertk.assertions.isNull
import kotlin.test.Test
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.datetime.LocalDateTime

class SqlDelightCollectionDaoTest {

  private val time = FakeFatherTime(created)

  @Test
  fun aCardThatWasNeverCollectedCountsZero() = testDb { db ->
    db.insertCards(testCard(CARD))

    assertThat(dao(db).observeByCard(CARD).first()).isEqualTo(CollectionCount(CARD))
  }

  @Test
  fun everyVariantRoundTripsAndAccumulates() = testDb { db ->
    val dao = dao(db)
    db.insertCards(testCard(CARD))

    dao.incrementCounts(
      cardId = CARD,
      normal = 1,
      holofoil = 2,
      reverseHolofoil = 3,
      firstEditionNormal = 4,
      firstEditionHolofoil = 5,
    )
    assertThat(dao.observeByCard(CARD).first()).isEqualTo(CollectionCount(CARD, 1, 2, 3, 4, 5))

    dao.incrementCounts(CARD, normal = 10)
    dao.incrementCounts(CARD, firstEditionHolofoil = -4)
    assertThat(dao.observeByCard(CARD).first()).isEqualTo(CollectionCount(CARD, 11, 2, 3, 4, 1))
  }

  @Test
  fun incrementingMovesUpdatedAt() = testDb { db ->
    val dao = dao(db)
    db.insertCards(testCard(CARD))
    dao.incrementCounts(CARD, normal = 1)
    assertThat(db.collectionQueries.getByCard(CARD).executeAsOne().updatedAt).isEqualTo(created)

    time.now = edited
    dao.incrementCounts(CARD, normal = 1)

    assertThat(db.collectionQueries.getByCard(CARD).executeAsOne().updatedAt).isEqualTo(edited)
  }

  @Test
  fun theRowIsDeletedOnceEveryVariantIsZero() = testDb { db ->
    val dao = dao(db)
    db.insertCards(testCard(CARD))
    dao.incrementCounts(CARD, normal = 1, holofoil = 1)

    dao.incrementCounts(CARD, normal = -1)
    assertThat(db.collectionQueries.getByCard(CARD).executeAsOneOrNull()).isNotNull()

    dao.incrementCounts(CARD, holofoil = -1)
    assertThat(db.collectionQueries.getByCard(CARD).executeAsOneOrNull()).isNull()
    assertThat(dao.observeByCard(CARD).first()).isEqualTo(CollectionCount(CARD))
  }

  @Test
  fun decrementingACardThatWasNeverCollectedStoresNothing() = testDb { db ->
    val dao = dao(db)
    db.insertCards(testCard(CARD))

    dao.incrementCounts(CARD, normal = -1)

    assertThat(db.collectionQueries.getByCard(CARD).executeAsOneOrNull()).isNull()
  }

  @Test
  fun currentBehaviour_aVariantCanGoNegativeWhileAnotherIsPositive() = testDb { db ->
    val dao = dao(db)
    db.insertCards(testCard(CARD))
    dao.incrementCounts(CARD, holofoil = 3)

    dao.incrementCounts(CARD, normal = -2)

    val count = dao.observeByCard(CARD).first()
    assertThat(count).isEqualTo(CollectionCount(CARD, normalCount = -2, holofoilCount = 3))
    assertThat(count.totalCount).isEqualTo(1)
  }

  @Test
  fun observeByExpansionSumsTheVariantsOfEachCardInThatExpansion() = testDb { db ->
    val dao = daoWithTwoExpansions(db)

    assertThat(dao.observeByExpansion("base1").first())
      .isEqualTo(Collection(mapOf("base1-1" to 6, "base1-2" to 1)))
    assertThat(dao.observeByExpansion("base2").first()).isEqualTo(Collection(mapOf("base2-1" to 1)))
    assertThat(dao.observeByExpansion("unknown").first()).isEqualTo(Collection.empty())
  }

  @Test
  fun observeAllCountsDistinctCardsPerExpansionRatherThanCopies() = testDb { db ->
    val dao = daoWithTwoExpansions(db)

    assertThat(dao.observeAll().first()).isEqualTo(Collection(mapOf("base1" to 2, "base2" to 1)))
  }

  @Test
  fun observeByCardEmitsAgainWhenTheCountChanges() = testDb { db ->
    val dao = dao(db)
    db.insertCards(testCard(CARD))

    dao.observeByCard(CARD).test {
      assertThat(awaitItem()).isEqualTo(CollectionCount(CARD))
      dao.incrementCounts(CARD, normal = 2)
      testScheduler.advanceUntilIdle()
      assertThat(expectMostRecentItem()).isEqualTo(CollectionCount(CARD, normalCount = 2))
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun collectingACardThatIsNotCachedFails_foreignKeysOn_android() = testDb { db ->
    val dao = dao(db)

    assertFailure { dao.incrementCounts("missing", normal = 1) }

    assertThat(dao.observeByCard("missing").first()).isEqualTo(CollectionCount("missing"))
  }

  @Test
  fun collectingACardThatIsNotCachedIsStoredButNotSummed_foreignKeysOff_iosAndDesktop() =
    testDb(foreignKeys = false) { db ->
      val dao = dao(db)

      dao.incrementCounts("missing", normal = 1)

      assertThat(dao.observeByCard("missing").first()).isEqualTo(CollectionCount("missing", normalCount = 1))
      assertThat(dao.observeAll().first()).isEqualTo(Collection.empty())
    }

  private fun TestScope.dao(db: DeckBoxDatabase): CollectionDao = SqlDelightCollectionDao(
    database = db,
    fatherTime = time,
    dispatcherProvider = asTestDispatcherProvider(),
  )

  private suspend fun TestScope.daoWithTwoExpansions(db: DeckBoxDatabase): CollectionDao = dao(db).apply {
    val base2 = testExpansion("base2")
    db.insertCards(
      testCard("base1-1"),
      testCard("base1-2"),
      testCard("base1-3"),
      testCard("base2-1", expansion = base2),
    )
    incrementCounts("base1-1", normal = 1, holofoil = 2, firstEditionNormal = 3)
    incrementCounts("base1-2", reverseHolofoil = 1)
    incrementCounts("base2-1", normal = 1)
  }
}

private const val CARD = "base1-1"
private val created = LocalDateTime(2024, 1, 1, 12, 30)
private val edited = LocalDateTime(2024, 2, 3, 4, 5, 6)
