package app.deckbox.games.api

import app.deckbox.backend.contract.search.Clause

/**
 * A fixed choice of cards to add to a deck from, such as basic Energy. Design 0006, section 3 and Appendix A.
 *
 * @property id kept in the card picker's screen key and resolved with [GameDefinition.picker]
 * @property labelKey resolved by the game's `ui` module
 * @property clauses the locked part of the search. The user's own filters are added to it
 */
data class Picker(
  val id: String,
  val labelKey: String,
  val clauses: List<Clause>,
)
