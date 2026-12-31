package app.deckbox.games.api

import app.deckbox.core.cards.Expansion

/**
 * Expansions listed under one heading, such as a series. Design 0006, Appendix A.
 *
 * @property title as the catalog gives it, so it is not a label key. Empty when the catalog gives none
 */
data class ExpansionGroup(
  val title: String,
  val expansions: List<Expansion>,
)
