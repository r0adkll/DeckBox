package app.deckbox.network.direct

import kotlinx.coroutines.flow.StateFlow

/**
 * The credits direct mode spends in a day, and the limit the user puts on them. Design 0005, section 4.
 *
 * This is the app's own count, and an estimate of Scrydex's. A request counts what its answer says it cost, also when it
 * fails, or what [CreditCosts] says if there is none. Checking a key is free: it is neither counted nor refused. A day is
 * a calendar day in the device's time zone.
 *
 * A call is not sent if its cost by [CreditCosts] would pass the limit, and fails with
 * [DailyCreditLimitReachedException]. That can be before the limit is reached, for a call of several requests.
 */
interface DirectModeUsage {

  /** The most credits to spend in a day, [DEFAULT_DAILY_CREDIT_LIMIT] unless the user changes it. Null is no limit. */
  var dailyCreditLimit: Int?

  /** Without the cost of requests that are still running. */
  fun observe(): StateFlow<DirectUsage>

  /** Puts the limit back to its default. Today's count is kept. */
  fun reset()

  companion object {
    /** About Scrydex's smallest plan, spread over a month. */
    const val DEFAULT_DAILY_CREDIT_LIMIT: Int = 150
  }
}

/** @property limit null when there is none */
data class DirectUsage(val spentToday: Int, val limit: Int?) {

  /** Whether nothing more is sent today. The count can be past the limit, when the user lowers the limit. */
  val isLimitReached: Boolean get() = limit != null && spentToday >= limit
}

/** Today's credit limit is reached, or the call needs more than what is left, so it was not sent. */
class DailyCreditLimitReachedException : Exception("Today's credit limit is reached")
