package app.deckbox.features.decks.test.validation

import app.deckbox.core.model.Card
import app.deckbox.core.model.Stacked
import app.deckbox.features.decks.api.validation.DeckValidation
import app.deckbox.features.decks.api.validation.DeckValidator

class FakeDeckValidator : DeckValidator {

  var validation = DeckValidation()
  val validatedCards = mutableListOf<List<Stacked<Card>>>()

  override suspend fun validate(cards: List<Stacked<Card>>): DeckValidation {
    validatedCards += cards
    return validation
  }
}
