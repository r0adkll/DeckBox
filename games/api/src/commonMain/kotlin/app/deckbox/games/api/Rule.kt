package app.deckbox.games.api

import app.deckbox.core.decks.DeckContents

/** One rule for building a deck. Design 0001, section 9. */
interface Rule {
  val name: String

  /**
   * Checks [deck], which must belong to the rule's game.
   *
   * A card whose values the rule needs and cannot read is reported as [ValidationIssue.Unchecked]. It is never
   * assumed to meet or to break the rule.
   */
  fun check(deck: DeckContents): Validation
}
