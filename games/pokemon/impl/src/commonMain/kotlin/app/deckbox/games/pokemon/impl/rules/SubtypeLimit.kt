package app.deckbox.games.pokemon.impl.rules

import app.deckbox.core.decks.DeckContents
import app.deckbox.games.api.Validation
import app.deckbox.games.api.ValidationIssue

/** Allows one card with [subtype] in the whole deck, whatever its name, and reports more as [code]. */
internal fun DeckContents.checkOneOf(subtype: String, code: String): Validation {
  val (cards, unchecked) = readCanonical()
  val matching = cards.filter { subtype in it.subtypes }
  val issues = if (matching.copies > LIMIT) {
    listOf(
      ValidationIssue.GameSpecific(
        code = code,
        args = listOf(matching.copies.toString(), LIMIT.toString()),
        cards = matching.keys,
      ),
    )
  } else {
    emptyList()
  }
  return Validation(issues + unchecked)
}

private const val LIMIT = 1
