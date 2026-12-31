package app.deckbox.features.decks.api.validation

import app.deckbox.core.cards.Stacked
import app.deckbox.core.model.Card

interface DeckValidator {

  suspend fun validate(cards: List<Stacked<Card>>): DeckValidation
}
