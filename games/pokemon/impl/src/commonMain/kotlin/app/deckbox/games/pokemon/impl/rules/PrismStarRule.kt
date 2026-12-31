package app.deckbox.games.pokemon.impl.rules

import app.deckbox.core.decks.DeckContents
import app.deckbox.games.api.Rule
import app.deckbox.games.api.Validation
import app.deckbox.games.api.ValidationIssue

/** A deck has at most one Prism Star card of each name, counted across prints. */
internal object PrismStarRule : Rule {
  override val name: String = "prism-star-rule"

  override fun check(deck: DeckContents): Validation {
    val (cards, unchecked) = deck.readCanonical()
    val tooMany = cards.filter { it.isPrismStar }
      .groupBy { it.nameEn }
      .filterValues { it.copies > LIMIT }
      .map { (name, prints) -> ValidationIssue.CopyLimit(name, prints.copies, LIMIT, prints.keys) }
    return Validation(tooMany + unchecked)
  }

  // GAP: whether Scrydex marks these cards by subtype, by the symbol in the name or by both waits for a live key
  private val CheckedCard.isPrismStar: Boolean get() = "Prism Star" in subtypes || "◇" in nameEn

  private const val LIMIT = 1
}
