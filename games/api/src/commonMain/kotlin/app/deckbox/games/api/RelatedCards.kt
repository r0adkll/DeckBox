package app.deckbox.games.api

import app.deckbox.backend.contract.search.CardQuery

/**
 * A row of cards on card detail. Design 0006, section 3 and Appendix A.
 *
 * A query cannot leave out the card it is about, so the screen drops that card from the results.
 *
 * @property labelKey resolved by the game's `ui` module. Rows of one card can share it
 * @property query to run in the language of the card it is about
 */
data class RelatedCards(
  val labelKey: String,
  val query: CardQuery,
)
