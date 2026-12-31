package app.deckbox.games.api

import app.deckbox.backend.contract.search.Clause

/**
 * A fixed choice of cards to add to a deck from, such as basic Energy. Design 0006, section 3 and Appendix A.
 *
 * @property id kept in the card picker's screen key and resolved with [GameDefinition.picker]
 * @property label words the locked part of the search, also when the picker is restored from its [id]
 * @property clauses the locked part of the search. The user's own filters are added to it
 */
data class Picker(
  val id: String,
  val label: Label,
  val clauses: List<Clause>,
)
