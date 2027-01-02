package app.deckbox.games.pokemon.impl.rules

import app.deckbox.core.decks.DeckContents
import app.deckbox.games.api.Rule
import app.deckbox.games.api.Validation
import app.deckbox.games.api.ValidationIssue

/** A deck has at most one Prism Star card of each name, counted across prints and ignoring case. */
internal object PrismStarRule : Rule {
  override val name: String = "prism-star-rule"

  override fun check(deck: DeckContents): Validation {
    val (cards, unchecked) = deck.readCanonical()
    val tooMany = cards.filter { it.isPrismStar }
      .groupByName()
      .filter { it.copies > LIMIT }
      .map { prints -> ValidationIssue.CopyLimit(prints.first().nameEn, prints.copies, LIMIT, prints.keys) }
    return Validation(tooMany + unchecked)
  }

  // All 27 English Prism Star cards measured have both the subtype and "◇" in the name. Either is accepted, because
  // GAP: no Japanese Prism Star card was seen.
  private val CheckedCard.isPrismStar: Boolean get() = "Prism Star" in subtypes || "◇" in nameEn

  private const val LIMIT = 1
}
