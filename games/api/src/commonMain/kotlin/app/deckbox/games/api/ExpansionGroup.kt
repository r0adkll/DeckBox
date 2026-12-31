package app.deckbox.games.api

import app.deckbox.core.cards.Expansion

/**
 * Expansions listed under one heading, such as a series. Design 0006, Appendix A.
 *
 * @property label the heading. A name that the catalog gives is an argument of it
 */
data class ExpansionGroup(
  val label: Label,
  val expansions: List<Expansion>,
)
