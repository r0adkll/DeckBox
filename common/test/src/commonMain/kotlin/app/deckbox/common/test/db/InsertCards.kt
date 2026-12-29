package app.deckbox.common.test.db

import app.deckbox.DeckBoxDatabase
import app.deckbox.core.model.Card
import app.deckbox.db.mapping.toEntity

/**
 * Inserts the base rows of [cards] and their expansions with the production queries. Abilities,
 * attacks and prices are not written.
 */
fun DeckBoxDatabase.insertCards(vararg cards: Card) {
  cards.forEach { card ->
    expansionQueries.insert(card.expansion.toEntity())
    cardQueries.insert(card.toEntity())
  }
}
