package app.deckbox.network.direct

import app.deckbox.core.logging.LogPriority
import app.deckbox.core.logging.bark
import app.deckbox.core.time.FatherTime
import app.deckbox.network.direct.DirectModeUsage.Companion.DEFAULT_DAILY_CREDIT_LIMIT
import com.russhwolf.settings.Settings
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.nanoseconds
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Today's count and the limit, in the app-wide preferences. Design 0005, section 4 and Appendix A, and design 0002,
 * "How credits are counted".
 *
 * The stored count includes what is reserved. So a reservation that the app did not live to settle is counted as spent
 * at the next start, without a key of its own.
 *
 * There must be only one over the same [settings], because it reads them only once.
 *
 * @param flushSettings saves the preferences before it returns. It throws if they could not be saved
 * @param scope lives as long as the app
 */
class StoredDirectModeUsage(
  private val settings: Settings,
  private val flushSettings: () -> Unit,
  private val fatherTime: FatherTime,
  scope: CoroutineScope,
) : DirectModeUsage {

  // All of this is changed only in `onToday`
  private var day = today()
  private var reserved = 0
  private val usage = MutableStateFlow(DirectUsage(storedCount(), storedLimit()))
  private val visibleUsage = usage.asStateFlow()

  /** What [DirectCatalogApi] pays from. Its functions write to the disk, so call them off the main thread. */
  internal val ledger: CreditLedger = object : CreditLedger {

    override suspend fun reserve(credits: Int): Boolean {
      val fits = onToday {
        val (spent, limit) = usage.value
        val fits = limit == null || credits <= limit - spent - reserved
        if (fits) {
          reserved += credits
          storeCount()
        }
        fits
      }
      if (fits) flush()
      return fits
    }

    override suspend fun settle(reserved: Int, spent: Int) {
      onToday {
        this@StoredDirectModeUsage.reserved -= reserved
        usage.update { it.copy(spentToday = it.spentToday + spent) }
        storeCount()
      }
      flush()
    }
  }

  init {
    // At the limit no request is made that would notice the new day. A single timer until midnight would be late after
    // the computer slept.
    scope.launch {
      while (true) {
        delay(untilNextMinute())
        onToday { }
      }
    }
  }

  override var dailyCreditLimit: Int?
    get() = usage.value.limit
    set(value) {
      onToday {
        val limit = value?.coerceAtLeast(0)
        settings.putInt(KEY_DAILY_LIMIT, limit ?: NO_LIMIT)
        usage.update { it.copy(limit = limit) }
      }
      flush()
    }

  override fun observe(): StateFlow<DirectUsage> = visibleUsage

  override fun reset() {
    onToday {
      settings.remove(KEY_DAILY_LIMIT)
      usage.update { it.copy(limit = DEFAULT_DAILY_CREDIT_LIMIT) }
    }
    flush()
  }

  /**
   * Runs [block] alone, with the count of today. What is still reserved goes over to a new day, because its requests
   * end there. It is saved at once, because a crash could come before any of them is settled.
   */
  private fun <T> onToday(block: () -> T): T {
    var isCarriedOver = false
    val result = synchronized(usage) {
      val today = today()
      if (today != day) {
        day = today
        usage.update { it.copy(spentToday = 0) }
        storeCount()
        isCarriedOver = reserved > 0
      }
      block()
    }
    if (isCarriedOver) flush()
    return result
  }

  private fun storeCount() {
    settings.putString(KEY_SPENT_DAY, day)
    settings.putInt(KEY_SPENT_COUNT, usage.value.spentToday + reserved)
  }

  /** What is in memory is right all the same, so a failure only matters if the app crashes. */
  private fun flush() {
    try {
      flushSettings()
    } catch (e: Exception) {
      bark(LogPriority.WARN, throwable = e) { "The daily credit limit and count could not be saved" }
    }
  }

  private fun storedCount(): Int =
    if (settings.getStringOrNull(KEY_SPENT_DAY) == day) settings.getInt(KEY_SPENT_COUNT, 0) else 0

  private fun storedLimit(): Int? =
    settings.getInt(KEY_DAILY_LIMIT, DEFAULT_DAILY_CREDIT_LIMIT).takeIf { it != NO_LIMIT }

  /** In the device's time zone. */
  private fun today(): String = fatherTime.now().date.toString()

  private fun untilNextMinute(): Duration =
    with(fatherTime.now()) { 1.minutes - second.seconds - nanosecond.nanoseconds }
}

private const val KEY_DAILY_LIMIT = "direct_daily_limit"
private const val KEY_SPENT_DAY = "direct_spent_day"
private const val KEY_SPENT_COUNT = "direct_spent_count"

/** Stored for no limit, because a limit that is not stored is the default. */
private const val NO_LIMIT = -1
