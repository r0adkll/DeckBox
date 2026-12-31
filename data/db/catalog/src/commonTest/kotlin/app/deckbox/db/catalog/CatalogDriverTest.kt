package app.deckbox.db.catalog

import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.db.SqlSchema
import app.cash.turbine.test
import app.deckbox.core.games.Game
import assertk.assertFailure
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.containsExactlyInAnyOrder
import assertk.assertions.containsOnly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isTrue
import kotlin.test.Test
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext

class CatalogDriverTest {

  // Versions

  @Test
  fun aVersionBumpOpensAnEmptyFileAndDeletesEveryOtherVersion() = runTest {
    val files = TestCatalogFiles()
    listOf(1, 3, 12).forEach { version ->
      val old = files.open(catalogFileName(version), CatalogDatabase.Schema)
      catalogDatabase(old).expansionsQueries.upsert(expansionRow)
      old.close()
    }
    files.open("user-1.db", CatalogDatabase.Schema).run {
      catalogDatabase(this).expansionsQueries.upsert(expansionRow)
      close()
    }

    val driver = CatalogDriver(files, version = 2)
    assertThat(driver.expansionCount()).isEqualTo(0L)

    assertThat(files.databases()).containsExactlyInAnyOrder("catalog-v2.db", "user-1.db")
    driver.close()
    files.cleanUp()
  }

  @Test
  fun rowsSurviveClosingAndReopeningTheSameVersion() = runTest {
    val files = TestCatalogFiles()
    CatalogDriver(files).run {
      catalogDatabase(this).expansionsQueries.upsert(expansionRow)
      close()
    }

    val driver = CatalogDriver(files)

    assertThat(catalogDatabase(driver).expansionsQueries.selectByKeys(listOf(expansionRow.key)).executeAsList())
      .containsExactly(expansionRow)
    driver.close()
    files.cleanUp()
  }

  @Test
  fun otherCatalogsMatchesOnlyCatalogFilesAndTheirJournals() {
    val names = listOf(
      "catalog-v1.db", "catalog-v1.db-wal", "catalog-v2.db-shm", "catalog-v10.db", "catalog-v10.db-journal",
      "deckbox.db", "user-a.db", "my-catalog-v3.db", "catalog-v4.db.bak", "catalog-vx.db",
    )

    assertThat(names.otherCatalogs(current = "catalog-v1.db")).containsOnly("catalog-v2.db", "catalog-v10.db")
  }

  @Test
  fun anOldFileThatCannotBeDeletedDoesNotStopTheDatabaseFromOpening() = runTest {
    val files = TestCatalogFiles()
    files.open(catalogFileName(1), CatalogDatabase.Schema).run {
      update("DELETE FROM expansions")
      close()
    }

    val driver = CatalogDriver(FailingDelete(files), version = 2)

    assertThat(driver.expansionCount()).isEqualTo(0L)
    driver.close()
    files.cleanUp()
  }

  // Clear

  @Test
  fun clearRemovesTheRowsAndTheDatabaseWorksAfterwards() = testCatalog {
    dao.saveCards(listOf(catalogCard))

    driver.clear()

    assertThat(dao.observeCards(listOf(cardRow.key)).first()).isEmpty()
    assertThat(driver.long("SELECT count(*) FROM card_variants")).isEqualTo(0L)
    assertThat(files.databases()).containsExactly(catalogFileName(CATALOG_CONTENT_VERSION))

    dao.saveExpansions(Game.Pokemon, "en", listOf(expansionRow), time1)
    dao.saveCards(listOf(catalogCard))
    assertThat(dao.observeCards(listOf(cardRow.key)).first()).containsExactly(catalogCard)
  }

  @Test
  fun clearWorksBeforeTheDatabaseIsFirstUsed() = testCatalog {
    driver.clear()

    assertThat(driver.expansionCount()).isEqualTo(0L)
  }

  @Test
  fun observersSeeAClearAndLaterWrites() = testCatalog {
    dao.saveExpansions(Game.Pokemon, "en", listOf(expansionRow), time1)

    dao.observeExpansions(Game.Pokemon, "en").test {
      assertThat(awaitItem().expansions).containsExactly(expansionRow)

      driver.clear()
      assertThat(awaitItem().expansions).isEmpty()

      dao.saveExpansions(Game.Pokemon, "en", listOf(changedExpansionRow), time2)
      assertThat(awaitItem().expansions).containsExactly(changedExpansionRow)
    }
  }

  @Test
  fun aFailedClearKeepsTheDatabaseUsable() = runTest {
    val files = TestCatalogFiles()
    val driver = CatalogDriver(FailingDelete(files))
    catalogDatabase(driver).expansionsQueries.upsert(expansionRow)

    assertFailure { driver.clear() }

    assertThat(driver.expansionCount()).isEqualTo(1L)
    driver.close()
    files.cleanUp()
  }

  @Test
  fun clearWaitsForARunningTransactionAndLetsItFinish() = testCatalog {
    val started = CompletableDeferred<Unit>()
    withContext(Dispatchers.Default) {
      val clear = launch {
        started.await()
        driver.clear()
      }
      db.transaction {
        db.expansionsQueries.upsert(expansionRow)
        started.complete(Unit)
        // Statements inside the transaction still run while the clear waits
        repeat(200) { assertThat(driver.expansionCount()).isEqualTo(1L) }
        assertThat(clear.isCompleted).isFalse()
      }
      clear.join()
    }

    assertThat(driver.expansionCount()).isEqualTo(0L)
  }

  @OptIn(ExperimentalCoroutinesApi::class)
  @Test
  fun rolledBackAndNestedTransactionsAreCountedOut() = testCatalog {
    db.transaction { rollback() }
    db.transaction { db.transaction { db.expansionsQueries.upsert(expansionRow) } }
    assertFailure { db.transaction { db.transaction { error("inner") } } }
    assertThat(driver.expansionCount()).isEqualTo(1L)

    // With nothing left running this does not reach the limit, which would take ten virtual seconds
    val before = test.testScheduler.currentTime
    driver.clear()

    assertThat(test.testScheduler.currentTime).isEqualTo(before)
    assertThat(driver.expansionCount()).isEqualTo(0L)
  }

  @Test
  fun clearAbandonsATransactionThatNeverEnds() = runTest {
    val driver = CatalogDriver(NeverEndingTransactions(), drainLimit = 50.milliseconds)
    driver.newTransaction()

    driver.clear()

    assertThat(driver.currentTransaction() == null).isTrue()
  }

  @Test
  fun clearFailsWhileAStatementIsStillRunning() = runTest {
    val files = TestCatalogFiles()
    val driver = CatalogDriver(files, drainLimit = 50.milliseconds)
    catalogDatabase(driver).expansionsQueries.upsert(expansionRow)
    val running = CompletableDeferred<Unit>()
    val clearFailed = CompletableDeferred<Unit>()

    withContext(Dispatchers.Default) {
      launch {
        running.await()
        assertFailure { driver.clear() }
        clearFailed.complete(Unit)
      }
      driver.executeQuery(
        identifier = null,
        sql = "SELECT count(*) FROM expansions",
        mapper = {
          running.complete(Unit)
          while (!clearFailed.isCompleted) driver.currentTransaction()
          QueryResult.Unit
        },
        parameters = 0,
      )
    }

    assertThat(driver.expansionCount()).isEqualTo(1L)
    driver.close()
    files.cleanUp()
  }

  @Test
  fun readsAndWritesDuringClearsDoNotFail() = testCatalog {
    withContext(Dispatchers.Default) {
      coroutineScope {
        val work = List(3) { worker ->
          async {
            repeat(60) { i ->
              if (worker == 0) {
                db.transaction { db.expansionsQueries.upsert(expansionRow.copy(name = "$i")) }
              } else {
                db.expansionsQueries.selectByKeys(listOf(expansionRow.key)).decodeAsList()
              }
            }
          }
        }
        repeat(10) { driver.clear() }
        work.awaitAll()
      }
      driver.clear()
    }

    assertThat(driver.expansionCount()).isEqualTo(0L)
  }

  private fun SqlDriver.expansionCount() = long("SELECT count(*) FROM expansions")

  private fun CatalogFiles.databases() = names().filter { it.endsWith(".db") }
}

private class FailingDelete(files: CatalogFiles) : CatalogFiles by files {
  override fun delete(name: String): Unit = error("$name is in use")
}

/** Its drivers start a transaction and never report the end of it, as after a commit that failed. */
private class NeverEndingTransactions : CatalogFiles {
  override fun names(): List<String> = emptyList()
  override fun delete(name: String) = Unit
  override fun open(name: String, schema: SqlSchema<QueryResult.Value<Unit>>): SqlDriver = FakeTransactionDriver()
}
