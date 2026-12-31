package app.deckbox.games.api

import app.deckbox.core.cards.Card
import app.deckbox.core.cards.CardKey
import app.deckbox.core.model.Stacked

/**
 * A headed part of a board, such as Pokémon's trainers. Design 0006, Appendix A.
 *
 * @property id stable, and unique among the sections of a board
 * @property symbol token of the header's icon, drawn by the game's `ui` module
 * @property tip shown while the section has no items. A section with neither is not drawn
 * @property exportName the heading in deck text. It belongs to that format, so it is plain English and not a label
 */
data class DeckSection(
  val id: String,
  val label: Label,
  val symbol: String?,
  val items: List<DeckItem>,
  val tip: DeckTip?,
  val exportName: String,
) {
  /** Copies of every card in the section. */
  val count: Int get() = items.sumOf { item -> item.cards.sumOf { it.count } }
}

/** What a [DeckSection] lists. Design 0006, Appendix A. */
sealed interface DeckItem {
  /** The cards of the item, in the order they are drawn. */
  val cards: List<Stacked<Card>>

  data class Single(val card: Stacked<Card>) : DeckItem {
    override val cards: List<Stacked<Card>> get() = listOf(card)
  }

  /**
   * Cards drawn together, such as an evolution line.
   *
   * @property stages the steps of the group, first to last, with a link drawn between each and the next. None is empty
   */
  data class Group(val stages: List<List<Stacked<Card>>>) : DeckItem {
    override val cards: List<Stacked<Card>> get() = stages.flatten()
  }
}

/**
 * Advice for an empty [DeckSection]. Design 0006, Appendix A.
 *
 * @property label resolved to a title, lines of advice and the button's text by the game's `ui` module
 * @property pickerId the [Picker] that the tip's button opens; null for a tip without one
 * @property suggestion null when there is nothing to suggest
 */
data class DeckTip(
  val label: Label,
  val pickerId: String?,
  val suggestion: CardSuggestion? = null,
)

/**
 * Cards to add to an empty [DeckSection]. Design 0006, section 3 ("Tips") and Appendix A.
 *
 * @property label says what to add and how many. Always shown, since it needs no card
 * @property count how many copies to add, at least 1
 * @property card shown, and added on tap, only when it is already stored. It is never fetched for this
 */
data class CardSuggestion(
  val label: Label,
  val count: Int,
  val card: CardKey,
)

/**
 * A number in the header of the deck builder. Design 0006, Appendix A.
 *
 * @property symbol token drawn beside the number by the game's `ui` module
 */
data class DeckCounter(
  val label: Label,
  val symbol: String?,
  val count: Int,
)
