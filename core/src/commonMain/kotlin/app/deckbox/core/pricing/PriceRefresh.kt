package app.deckbox.core.pricing

/**
 * Whether the prices of a deck or booster pack want a refresh: some were never fetched, or are past their freshness
 * window. Design 0004, section 3 and Appendix B.
 */
sealed interface PriceRefresh {

  /** Every price is stored and fresh enough, or belongs to a card that was reported missing. Also without cards. */
  data object None : PriceRefresh

  /**
   * In backend mode. The screen starts the refresh by itself, once, when it is opened. After a failure it offers to
   * try again.
   */
  data object Automatic : PriceRefresh

  /**
   * In direct mode. The refresh waits until the user asks for it.
   *
   * @property credits about how many of the user's credits it costs
   */
  data class OnRequest(val credits: Int) : PriceRefresh
}
