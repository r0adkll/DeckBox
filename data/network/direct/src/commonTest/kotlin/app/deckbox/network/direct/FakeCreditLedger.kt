package app.deckbox.network.direct

import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

/**
 * In memory. [reservations] has the size of each one that fitted. It does to a cancelled caller the worst that a ledger
 * on another thread could: [reserve] throws although it has reserved, and [settle] throws and has settled nothing.
 */
internal class FakeCreditLedger(var limit: Int? = null) : CreditLedger {

  var spent = 0
    private set
  var reserved = 0
    private set
  val reservations = mutableListOf<Int>()

  /** Called once a reservation is made. */
  var onReserved: suspend () -> Unit = {}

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
    currentCoroutineContext().ensureActive()
    if (reserved > this.reserved) error("$reserved credits are settled, and only ${this.reserved} are reserved")
    this.reserved -= reserved
    this.spent += spent
  }
}
