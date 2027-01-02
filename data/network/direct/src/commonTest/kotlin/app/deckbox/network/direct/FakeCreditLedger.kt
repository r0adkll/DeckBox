package app.deckbox.network.direct

import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

/**
 * In memory. [reservations] has the size of each one that fitted. Like a ledger that stores them on another thread, it
 * throws to a cancelled caller although it has done what it was asked.
 */
internal class FakeCreditLedger(var limit: Int? = null) : CreditLedger {

  var spent = 0
    private set
  var reserved = 0
    private set
  val reservations = mutableListOf<Int>()

  /** Called once a reservation is made. */
  var onReserved: () -> Unit = {}

  override suspend fun reserve(credits: Int): Boolean {
    val limit = limit
    if (limit != null && spent + reserved + credits > limit) return false
    reserved += credits
    reservations += credits
    onReserved()
    currentCoroutineContext().ensureActive()
    return true
  }

  override suspend fun settle(reserved: Int, spent: Int) {
    this.reserved -= reserved
    this.spent += spent
    currentCoroutineContext().ensureActive()
  }
}
