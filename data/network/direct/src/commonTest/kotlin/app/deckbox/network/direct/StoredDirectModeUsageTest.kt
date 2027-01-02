package app.deckbox.network.direct

import app.deckbox.common.test.time.FakeFatherTime
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isNull
import assertk.assertions.isSameInstanceAs
import assertk.assertions.isTrue
import kotlin.test.Test
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.datetime.LocalDateTime

/** Design 0005, section 4 and Appendix A, and design 0002, "How credits are counted". */
@OptIn(ExperimentalCoroutinesApi::class)
class StoredDirectModeUsageTest {

  private val settings = SavedSettings()
  private val time = FakeFatherTime(LocalDateTime(2026, 12, 31, 12, 0))

  @Test
  fun startsWithTheDefaultLimitAndNothingSpent() = runTest {
    assertThat(usage().observe().value).isEqualTo(DirectUsage(spentToday = 0, limit = 150))
  }

  // Reserve

  @Test
  fun aCallFitsUpToTheLimitAndNotPastIt() = runTest {
    val usage = usage(limit = 10)
    usage.spend(6)

    assertThat(usage.ledger.reserve(5)).isFalse()
    assertThat(usage.ledger.reserve(4)).isTrue()
    assertThat(usage.ledger.reserve(1)).isFalse()
  }

  @Test
  fun aCallThatDoesNotFitReservesNothing() = runTest {
    val usage = usage(limit = 3)

    assertThat(usage.ledger.reserve(4)).isFalse()

    assertThat(usage.ledger.reserve(3)).isTrue()
  }

  @Test
  fun whatIsReservedIsNotShown() = runTest {
    val usage = usage(limit = 3)

    usage.ledger.reserve(3)
    assertThat(usage.observe().value).isEqualTo(DirectUsage(spentToday = 0, limit = 3))

    usage.ledger.settle(reserved = 1, spent = 1)
    assertThat(usage.observe().value).isEqualTo(DirectUsage(spentToday = 1, limit = 3))
  }

  @Test
  fun concurrentCallsCannotPassTheLimit() = runTest {
    repeat(20) {
      val usage = StoredDirectModeUsage(SavedSettings(), {}, time, backgroundScope)
      usage.dailyCreditLimit = 100

      val isReserved = withContext(Dispatchers.Default) {
        List(400) {
          async {
            usage.ledger.reserve(1).also { if (it) usage.ledger.settle(reserved = 1, spent = 1) }
          }
        }.awaitAll()
      }

      assertThat(isReserved.count { it }).isEqualTo(100)
      assertThat(usage.observe().value.spentToday).isEqualTo(100)
    }
  }

  // Settle

  @Test
  fun whatWasSpentReplacesWhatWasReserved() = runTest {
    for ((spent, left) in mapOf(0 to 10, 2 to 8, 5 to 5)) {
      val usage = StoredDirectModeUsage(SavedSettings(), {}, time, backgroundScope)
      usage.dailyCreditLimit = 10
      usage.ledger.reserve(2)

      usage.ledger.settle(reserved = 2, spent = spent)

      assertThat(usage.observe().value.spentToday).isEqualTo(spent)
      assertThat(usage.ledger.reserve(left + 1), "one more than $left").isFalse()
      assertThat(usage.ledger.reserve(left), "$left").isTrue()
    }
  }

  // Restart

  @Test
  fun theCountAndTheLimitSurviveARestart() = runTest {
    usage(limit = 20).spend(7)

    assertThat(usage(settings.afterQuit()).observe().value).isEqualTo(DirectUsage(spentToday = 7, limit = 20))
    assertThat(usage(settings.afterCrash()).observe().value.spentToday).isEqualTo(7)
  }

  @Test
  fun reservationsFoundAtTheStartCountAsSpent() = runTest {
    val usage = usage()
    usage.spend(7)
    usage.ledger.reserve(3)
    usage.ledger.settle(reserved = 1, spent = 1)

    val restarted = usage(settings.afterCrash())

    assertThat(restarted.observe().value.spentToday).isEqualTo(10)
  }

  /** What was released must not come back after a crash, and a request that cost more must not be forgotten. */
  @Test
  fun aSettlementIsSavedAtOnce() = runTest {
    val usage = usage()

    usage.ledger.reserve(3)
    usage.ledger.settle(reserved = 3, spent = 0)
    assertThat(usage(settings.afterCrash()).observe().value.spentToday).isEqualTo(0)

    usage.ledger.reserve(1)
    usage.ledger.settle(reserved = 1, spent = 4)
    assertThat(usage(settings.afterCrash()).observe().value.spentToday).isEqualTo(4)
  }

  @Test
  fun preferencesThatCannotBeSavedStopNothing() = runTest {
    settings.isBroken = true
    val usage = usage(limit = 2)

    usage.spend(2)

    assertThat(usage.observe().value.spentToday).isEqualTo(2)
    assertThat(usage.ledger.reserve(1)).isFalse()
  }

  /** Design 0005, Appendix A. */
  @Test
  fun theKeysAreThoseOfTheDesign() = runTest {
    usage(limit = 20).spend(7)

    assertThat(settings.toMap()).isEqualTo(
      mapOf("direct_daily_limit" to 20, "direct_spent_day" to "2026-12-31", "direct_spent_count" to 7),
    )
  }

  // A new day

  @Test
  fun aRestartOnAnotherDayStartsAgain() = runTest {
    usage(limit = 20).spend(7)
    time.now = LocalDateTime(2027, 1, 1, 0, 0)

    assertThat(usage(settings.afterQuit()).observe().value).isEqualTo(DirectUsage(spentToday = 0, limit = 20))
  }

  @Test
  fun aNewDayHasAllItsCreditsAtOnce() = runTest {
    val usage = usage(limit = 5)
    usage.spend(5)
    assertThat(usage.ledger.reserve(1)).isFalse()

    time.now = LocalDateTime(2027, 1, 1, 0, 0)

    assertThat(usage.ledger.reserve(5)).isTrue()
    usage.ledger.settle(reserved = 5, spent = 1)
    assertThat(usage.observe().value.spentToday).isEqualTo(1)
    assertThat(usage(settings.afterCrash()).observe().value.spentToday).isEqualTo(1)
  }

  /** At the limit nothing is asked of the ledger any more, so it has to notice the day by itself. */
  @Test
  fun aNewDayIsSeenWithoutARequest() = runTest {
    time.now = LocalDateTime(2026, 12, 31, 23, 59, 30)
    val usage = usage(limit = 5)
    usage.spend(5)
    val seen = mutableListOf<Int>()
    backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
      usage.observe().collect { seen += it.spentToday }
    }

    advanceTimeBy(29.seconds)
    time.now = LocalDateTime(2026, 12, 31, 23, 59, 59)
    runCurrent()
    assertThat(seen).containsExactly(5)

    time.now = LocalDateTime(2027, 1, 1, 0, 0)
    advanceTimeBy(1.seconds)
    runCurrent()
    assertThat(seen).containsExactly(5, 0)
  }

  /** A timer stands still while the computer sleeps, so the clock is read again and again. */
  @Test
  fun aDayThatBeganDuringSleepIsSeenWithinAMinute() = runTest {
    val usage = usage(limit = 5)
    usage.spend(5)
    time.now = LocalDateTime(2027, 1, 1, 9, 0)

    advanceTimeBy(1.minutes)
    runCurrent()

    assertThat(usage.observe().value.isLimitReached).isFalse()
  }

  /** Scrydex charges for a request when it answers it. */
  @Test
  fun aRequestThatEndsOnTheNextDayCountsThere() = runTest {
    val usage = usage(limit = 5)
    usage.spend(3)
    usage.ledger.reserve(2)
    time.now = LocalDateTime(2027, 1, 1, 0, 0)

    assertThat(usage.ledger.reserve(4), "with 2 reserved").isFalse()
    usage.ledger.settle(reserved = 2, spent = 2)

    assertThat(usage.observe().value.spentToday).isEqualTo(2)
    assertThat(usage(settings.afterCrash()).observe().value.spentToday).isEqualTo(2)
  }

  /** The day is stored when it begins, or a crash before the next settlement would leave them on the day before. */
  @Test
  fun reservationsFromBeforeMidnightCountAfterACrash() = runTest {
    val usage = usage()
    usage.spend(3)
    usage.ledger.reserve(2)
    time.now = LocalDateTime(2027, 1, 1, 0, 0)
    advanceTimeBy(1.minutes)
    runCurrent()

    assertThat(usage(settings.afterCrash()).observe().value.spentToday).isEqualTo(2)
  }

  // The limit

  @Test
  fun aNewLimitIsSavedAtOnce() = runTest {
    val usage = usage()

    for (limit in listOf(40, null)) {
      usage.dailyCreditLimit = limit
      assertThat(usage(settings.afterCrash()).dailyCreditLimit).isEqualTo(limit)
    }

    usage.reset()
    assertThat(usage(settings.afterCrash()).dailyCreditLimit).isEqualTo(150)
  }

  @Test
  fun aLimitThatCannotBeSavedHoldsUntilTheAppEnds() = runTest {
    settings.isBroken = true
    val usage = usage()

    usage.dailyCreditLimit = 2
    assertThat(usage.ledger.reserve(3)).isFalse()

    usage.reset()
    assertThat(usage.ledger.reserve(3)).isTrue()
  }

  @Test
  fun withoutALimitEverythingFits() = runTest {
    val usage = usage(limit = null)
    usage.spend(10_000)

    assertThat(usage.ledger.reserve(1_000)).isTrue()
    assertThat(usage.observe().value).isEqualTo(DirectUsage(spentToday = 10_000, limit = null))
  }

  /** Not the same as a limit that was never set. */
  @Test
  fun noLimitSurvivesARestart() = runTest {
    usage(limit = null)

    val restarted = usage(settings.afterQuit())

    assertThat(restarted.dailyCreditLimit).isNull()
    assertThat(restarted.ledger.reserve(1_000)).isTrue()
  }

  @Test
  fun aLimitOfZeroAllowsNothing() = runTest {
    for (limit in listOf(0, -1)) {
      val usage = usage(limit = limit)

      assertThat(usage.ledger.reserve(1)).isFalse()
      assertThat(usage(settings.afterQuit()).dailyCreditLimit).isEqualTo(0)
    }
  }

  @Test
  fun aLimitThatIsLoweredBelowTheCountKeepsIt() = runTest {
    val usage = usage()
    usage.spend(8)

    usage.dailyCreditLimit = 5
    assertThat(usage.observe().value).isEqualTo(DirectUsage(spentToday = 8, limit = 5))
    assertThat(usage.ledger.reserve(1)).isFalse()

    usage.dailyCreditLimit = 9
    assertThat(usage.ledger.reserve(1)).isTrue()
  }

  @Test
  fun resetRestoresTheDefaultLimitAndKeepsTheCount() = runTest {
    for (limit in listOf(10, null)) {
      val settings = SavedSettings()
      val usage = usage(settings)
      usage.dailyCreditLimit = limit
      usage.spend(7)

      usage.reset()

      val expected = DirectUsage(spentToday = 7, limit = 150)
      assertThat(usage.observe().value, "$limit").isEqualTo(expected)
      assertThat(usage.dailyCreditLimit, "$limit").isEqualTo(150)
      assertThat(usage(settings.afterQuit()).observe().value, "$limit after a restart").isEqualTo(expected)
    }
  }

  /** A screen observes it in composition. */
  @Test
  fun observeGivesTheSameFlow() = runTest {
    val usage = usage()

    assertThat(usage.observe()).isSameInstanceAs(usage.observe())
  }

  private fun TestScope.usage(settings: SavedSettings = this@StoredDirectModeUsageTest.settings) =
    StoredDirectModeUsage(settings, settings::flush, time, backgroundScope)

  private fun TestScope.usage(limit: Int?) = usage().apply { dailyCreditLimit = limit }

  private suspend fun StoredDirectModeUsage.spend(credits: Int) {
    ledger.reserve(credits)
    ledger.settle(reserved = credits, spent = credits)
  }
}
