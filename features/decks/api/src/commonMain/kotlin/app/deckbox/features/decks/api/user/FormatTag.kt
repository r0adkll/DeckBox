package app.deckbox.features.decks.api.user

import app.deckbox.games.api.DeckFormat
import app.deckbox.games.api.GameDefinition
import app.deckbox.games.api.Validation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

/**
 * The format a deck is tagged with: the first of its game's in which every card is legal. Design 0006, section 3, "Deck
 * tags".
 *
 * It is about the cards alone, so an unfinished deck has one too. It is null for a deck with a card that is not known
 * to be legal in any format.
 *
 * @param definition of the deck's game, or null when this build has none. Without it, or while the game has no legality
 * data, no deck has a tag and none is checked.
 */
fun UserDeckRepository.observeFormatTag(deckId: String, definition: GameDefinition?): Flow<DeckFormat?> {
  if (definition == null || !definition.capabilities.hasLegalityData) return flowOf(null)

  val formats = definition.formats
  return observeValidations(deckId, formats.mapTo(mutableSetOf<String?>(null)) { it.id })
    .map { checks -> checks?.let { formats.firstOrNull { format -> checks.passes(format) } } }
    .distinctUntilChanged()
}

/** What is wrong with the deck whatever its format does not count against this one. */
private fun Map<String?, Validation>.passes(format: DeckFormat): Boolean {
  val inAnyFormat = getValue(null).issues.toSet()
  return getValue(format.id).issues.all { it in inAnyFormat }
}
