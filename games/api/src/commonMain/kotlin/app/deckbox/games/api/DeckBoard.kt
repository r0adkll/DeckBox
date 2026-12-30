package app.deckbox.games.api

/**
 * A named part of a deck. Design 0006, Appendix A.
 *
 * @property id stored with each card of a deck, and the key of the board in the deck's contents
 * @property min fewest cards the board may hold; null when there is no limit
 * @property max most cards the board may hold; null when there is no limit
 * @property pickerId the picker that adds cards to the board; null for the unrestricted one
 */
data class DeckBoard(
  val id: String,
  val kind: Kind,
  val min: Int?,
  val max: Int?,
  val pickerId: String? = null,
) {
  /** How the deck builder draws a board. Design 0006, Appendix D. */
  enum class Kind {
    /** The main list. */
    Main,

    /** A slot above the main list, such as a leader. */
    Pinned,

    /** A list below the main one with its own heading, such as a sideboard. */
    Section,
  }
}
