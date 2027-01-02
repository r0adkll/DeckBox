package app.deckbox.games.pokemon.impl.rules

import app.deckbox.core.decks.DeckContents
import app.deckbox.games.api.Rule
import app.deckbox.games.api.Validation
import app.deckbox.games.api.ValidationIssue

/**
 * A deck has at most four cards of one name, except basic Energy.
 *
 * Prints are matched on the English name only, never on the printed one, and ignoring case: Scrydex has both "Ho-Oh"
 * and "Ho-oh". The first spelling in the deck is the one reported. Design 0001, section 3.
 */
internal object DuplicateRule : Rule {
  override val name: String = "duplicate-rule"

  override fun check(deck: DeckContents): Validation {
    val (cards, unchecked) = deck.readCanonical()
    val tooMany = cards.groupByName()
      .filter { prints -> prints.copies > LIMIT && prints.none { it.isBasicEnergy } }
      .map { prints -> ValidationIssue.CopyLimit(prints.first().nameEn, prints.copies, LIMIT, prints.keys) }
    return Validation(tooMany + unchecked)
  }

  /** The name counts as well, because some basic Energy cards say it only there: "Basic Fire Energy". */
  private val CheckedCard.isBasicEnergy: Boolean
    get() = supertype == SUPERTYPE_ENERGY && (SUBTYPE_BASIC in subtypes || isNamedBasicEnergy)

  private val CheckedCard.isNamedBasicEnergy: Boolean
    get() = nameEn.contains("Basic", ignoreCase = true) && nameEn.contains("Energy", ignoreCase = true)

  private const val LIMIT = 4
}
