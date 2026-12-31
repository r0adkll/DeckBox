package app.deckbox.games.api

import app.deckbox.core.cards.Card
import app.deckbox.core.model.Stacked

/**
 * A headed part of a board, such as Pokémon's trainers. Design 0006, Appendix A.
 *
 * @property id stable, and unique among the sections of a board
 * @property labelKey resolved by the game's `ui` module
 * @property symbol token of the header's icon, drawn by the game's `ui` module
 * @property tip shown while the section has no items. A screen that gives no advice leaves out an empty section
 */
data class DeckSection(
  val id: String,
  val labelKey: String,
  val symbol: String?,
  val items: List<DeckItem>,
  val tip: DeckTip?,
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
 * @property labelKey resolved by the game's `ui` module
 * @property pickerId the [Picker] that the tip's button opens; null for a tip without one
 */
data class DeckTip(
  val labelKey: String,
  val pickerId: String?,
)

/**
 * A number in the header of the deck builder. Design 0006, Appendix A.
 *
 * @property labelKey resolved by the game's `ui` module
 * @property symbol token drawn beside the number by the game's `ui` module
 */
data class DeckCounter(
  val labelKey: String,
  val symbol: String?,
  val count: Int,
)
