package app.deckbox.db.user

import app.deckbox.common.test.coroutines.asTestDispatcherProvider
import app.deckbox.core.coroutines.DispatcherProvider
import assertk.assertFailure
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isInstanceOf
import assertk.assertions.isTrue
import kotlin.test.Test
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent

/** Design 0001, section 5.4, rule 6, and design 0007, section 8, step 1. */
@OptIn(ExperimentalCoroutinesApi::class)
class UserDatabaseWriterTest : UserDatabaseTestCase() {

  @Test
  fun aWriteReturnsItsResultAndIsStored() = testUserDb { db ->
    val name = writer(db).write {
      deckQueries.upsert(testDeck())
      deckQueries.selectById("deck").executeAsOne().name
    }

    assertThat(name).isEqualTo("Deck deck")
    assertThat(db.deckIds()).containsExactly("deck")
  }

  @Test
  fun aWriteThatFailsStoresNothingAndDoesNotStopTheNext() = testUserDb { db ->
    val writer = writer(db)

    assertFailure {
      writer.write {
        deckQueries.upsert(testDeck("a"))
        error("failed")
      }
    }
    writer.write { deckQueries.upsert(testDeck("b")) }

    assertThat(db.deckIds()).containsExactly("b")
  }

  @Test
  fun writesRunInTheOrderTheyArrive() = testUserDb { db ->
    val writer = writer(db)
    val order = mutableListOf<Int>()

    (1..5).map { async { writer.write { order += it } } }.awaitAll()

    assertThat(order).containsExactly(1, 2, 3, 4, 5)
  }

  @Test
  fun aQueuedWriteIsCarriedOutWhenItsCallerIsCancelled() = testUserDb { db ->
    val writer = writer(db)
    val caller = launch(start = CoroutineStart.UNDISPATCHED) {
      writer.write { deckQueries.upsert(testDeck()) }
    }
    assertThat(db.deckIds()).isEmpty()

    caller.cancelAndJoin()
    runCurrent()

    assertThat(db.deckIds()).containsExactly("deck")
  }

  @Test
  fun anExclusiveWriteLetsQueuedWritesFinishAndRefusesLaterOnes() = testUserDb { db ->
    val writer = writer(db)
    val release = CompletableDeferred<Unit>()
    var seen: List<String>? = null

    val queued = async { writer.write { deckQueries.upsert(testDeck("queued")) } }
    val exclusive = async {
      writer.writeExclusively {
        seen = it.deckIds()
        release.await()
      }
    }
    val late = async { runCatching { writer.write { deckQueries.upsert(testDeck("late")) } } }
    runCurrent()

    assertThat(queued.isCompleted).isTrue()
    assertThat(seen.orEmpty()).containsExactly("queued")
    assertThat(late.await().exceptionOrNull()!!).isInstanceOf<WriteRefusedException>()

    release.complete(Unit)
    exclusive.await()
    assertThat(db.deckIds()).containsExactly("queued")

    writer.write { deckQueries.upsert(testDeck("after")) }
    assertThat(db.deckIds()).containsExactly("after", "queued")
  }

  @Test
  fun anExclusiveWriteCanUseItsOwnTransactionAndVacuum() = testDriver { driver ->
    val db = createUserDatabase(driver)
    val writer = writer(db)
    writer.write { deckQueries.upsert(testDeck()) }

    val truncated = writer.writeExclusively {
      it.transaction {
        it.deckQueries.softDelete(now = T1, id = "deck")
        it.deckQueries.purge()
      }
      driver.execute(null, "VACUUM", 0)
      driver.truncateWriteAheadLog()
    }

    assertThat(truncated).isTrue()
    assertThat(db.deckIds()).isEmpty()
  }

  @Test
  fun writesAreAcceptedAgainAfterAnExclusiveWriteFails() = testUserDb { db ->
    val writer = writer(db)

    assertFailure { writer.writeExclusively { error("failed") } }
    writer.write { deckQueries.upsert(testDeck()) }

    assertThat(db.deckIds()).containsExactly("deck")
  }

  @Test
  fun aSecondExclusiveWriteIsRefused() = testUserDb { db ->
    val writer = writer(db)
    val release = CompletableDeferred<Unit>()
    val first = async { writer.writeExclusively { release.await() } }
    runCurrent()

    assertFailure { writer.writeExclusively { } }.isInstanceOf<WriteRefusedException>()

    release.complete(Unit)
    first.await()
  }

  @Test
  fun anExclusiveWriteGoesOnWhenItsCallerIsCancelled() = testUserDb { db ->
    val writer = writer(db)
    val release = CompletableDeferred<Unit>()
    val caller = launch {
      writer.writeExclusively {
        release.await()
        it.deckQueries.upsert(testDeck())
      }
    }
    runCurrent()

    caller.cancelAndJoin()
    release.complete(Unit)
    runCurrent()

    assertThat(db.deckIds()).containsExactly("deck")
  }

  /** On real dispatchers like the app's, where a slow write blocks the only database thread. */
  @Test
  fun anExclusiveWriteGivesUpWhenTheQueueTakesTooLong() = testUserDb { db ->
    val writer = QueueingUserDatabaseWriter(
      db,
      DispatcherProvider(
        io = Dispatchers.Default,
        databaseWrite = Dispatchers.Default.limitedParallelism(1),
        databaseRead = Dispatchers.Default,
        computation = Dispatchers.Default,
        main = Dispatchers.Default,
      ),
    )
    val release = CompletableDeferred<Unit>()
    var ran = false
    val slow = async(start = CoroutineStart.UNDISPATCHED) {
      writer.write {
        runBlocking { release.await() }
        deckQueries.upsert(testDeck("slow"))
      }
    }

    assertFailure { writer.writeExclusively(50.milliseconds) { ran = true } }
      .isInstanceOf<WritesPendingException>()

    release.complete(Unit)
    slow.await()
    writer.write { deckQueries.upsert(testDeck("after")) }
    assertThat(ran).isFalse()
    assertThat(db.deckIds()).containsExactly("after", "slow")
  }

  private fun TestScope.writer(db: UserDatabase) = QueueingUserDatabaseWriter(db, asTestDispatcherProvider())

  private fun UserDatabase.deckIds(): List<String> = deckQueries.selectAll().executeAsList().map { it.id }
}
