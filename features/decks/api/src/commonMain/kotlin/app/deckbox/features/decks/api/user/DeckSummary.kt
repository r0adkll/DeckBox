package app.deckbox.features.decks.api.user

import app.deckbox.core.decks.Deck

/**
 * What a list of decks shows.
 *
 * @property cardCount copies on every board
 * @property images small images of its cards, each once, in the order the cards were added. A card without one is left
 * out.
 */
data class DeckSummary(
  val deck: Deck,
  val cardCount: Int,
  val images: List<String>,
)
