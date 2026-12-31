package app.deckbox.games.api

import app.deckbox.core.cards.Card

/**
 * A format decks are built for. Design 0001, section 9.
 *
 * @property id stored on a deck, and the key of the format in [Card.legalities]
 * @property labelKey resolved by the game's `ui` module
 * @property legalValues the upstream values that mean a card is legal, compared ignoring case
 */
data class DeckFormat(
  val id: String,
  val labelKey: String,
  val legalValues: Set<String>,
) {
  /**
   * Whether [card] is known to be legal in this format.
   *
   * False does not mean banned: a missing legality, and a value that is not in [legalValues], are not legal either.
   */
  fun isKnownLegal(card: Card): Boolean {
    val legality = card.legalities[id] ?: return false
    return legalValues.any { it.equals(legality.value, ignoreCase = true) }
  }
}
