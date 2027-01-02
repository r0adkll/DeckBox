package app.deckbox.network.direct

/**
 * Where direct mode's requests are paid from: today's count and the limit that [DirectModeUsage] shows. Design 0002,
 * "How credits are counted".
 *
 * [DirectCatalogApi] says what was sent and what it cost. An implementation stores the numbers, so that a crash cannot
 * lose any, and decides what fits. It has to:
 *
 * - keep [reserve] from passing the limit when calls run at the same time
 * - save a reservation before [reserve] returns, and count those that it finds at the start of the app as spent
 * - leave reservations out of [DirectModeUsage.observe]
 *
 * [StoredDirectModeUsage] has it.
 *
 * Neither function throws.
 */
internal interface CreditLedger {

  /**
   * Sets [credits] aside before the first request of a call is sent.
   *
   * @return false if today's count and everything that is reserved would pass the limit with them, and then nothing may
   * be sent
   */
  suspend fun reserve(credits: Int): Boolean

  /** Ends the reservation of [reserved] credits, of which [spent] were spent. That can be none, and it can be more. */
  suspend fun settle(reserved: Int, spent: Int)
}
