package app.deckbox.games.pokemon.impl.rules

import app.deckbox.core.decks.DeckContents
import app.deckbox.games.api.Rule
import app.deckbox.games.api.Validation
import app.deckbox.games.api.ValidationIssue
import app.deckbox.games.pokemon.impl.MainBoard

/** A deck has exactly 60 cards. It reads no card values, so cards that cannot be checked count too. */
internal object SizeRule : Rule {
  override val name: String = "size-rule"

  override fun check(deck: DeckContents): Validation {
    val size = deck.allCards.sumOf { it.count }
    val min = MainBoard.min
    val max = MainBoard.max
    return if ((min != null && size < min) || (max != null && size > max)) {
      Validation(listOf(ValidationIssue.DeckSize(actual = size, min = min, max = max)))
    } else {
      Validation.Valid
    }
  }
}
