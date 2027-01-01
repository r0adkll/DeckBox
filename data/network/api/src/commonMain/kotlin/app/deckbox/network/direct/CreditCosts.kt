package app.deckbox.network.direct

/**
 * What each kind of request costs in direct mode, in the user's Scrydex credits. Today's count, the cost table in
 * settings and the refresh buttons take their numbers from here, so that they agree. Design 0002, "Direct mode", and
 * design 0005, Appendix E.
 *
 * **Provisional.** These are estimates from Scrydex's published rates. The verification spike (#425) replaces them
 * with measured ones.
 *
 * Whatever is not listed is free: stored cards and prices, one expansion (it comes from the list), and decks.
 */
object CreditCosts {

  /** The cards in a full page of an expansion or a search, and the most in one batch. */
  const val CARDS_PER_PAGE: Int = 100

  /** A page of the expansion list. */
  const val EXPANSION_LIST_PAGE: Int = 1

  /** A page of an expansion's cards, with their prices. */
  const val EXPANSION_CARDS_PAGE: Int = 1

  const val SEARCH_PAGE: Int = 1

  /** One card with its prices, whether it is loaded for the first time or refreshed. */
  const val CARD: Int = 1

  /**
   * A batch of cards or of prices, for one game and language. Assumes that Scrydex can search by several ids, which
   * is unverified; the fallback can cost more.
   */
  const val CARD_BATCH: Int = 1

  /** One request to the usage endpoint. Whether Scrydex charges for it is unverified. */
  const val KEY_CHECK: Int = 1

  /** [cardCount] cards of one game and language, asked for by their ids. */
  fun cardBatches(cardCount: Int): Int = pages(cardCount) * CARD_BATCH

  /** An expansion with [cardCount] cards, loaded or refreshed as a whole. */
  fun expansionCards(cardCount: Int): Int = pages(cardCount) * EXPANSION_CARDS_PAGE

  /** The list of a game's expansions in one language, as a whole. Assumes pages of the same size as those of cards. */
  fun expansionList(expansionCount: Int): Int = pages(expansionCount).coerceAtLeast(1) * EXPANSION_LIST_PAGE

  /** A search of which [pageCount] pages are stored, refreshed as a whole. */
  fun searchPages(pageCount: Int): Int = pageCount * SEARCH_PAGE

  private fun pages(cardCount: Int): Int = (cardCount + CARDS_PER_PAGE - 1) / CARDS_PER_PAGE
}
