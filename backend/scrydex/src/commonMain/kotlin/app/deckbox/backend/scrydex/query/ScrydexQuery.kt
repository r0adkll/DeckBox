package app.deckbox.backend.scrydex.query

/** What became of a search on its way to Scrydex. See [toScrydexQuery]. */
sealed interface ScrydexQuery {

  /**
   * A search that can be sent with `ScrydexApi.cards`.
   *
   * @property q not encoded, and never empty
   */
  data class Ready(val q: String, val orderBy: String) : ScrydexQuery

  /**
   * A search that must not be sent, because it would cost a credit and could not give the right cards.
   *
   * @property detail for a log. It has no text of the user's.
   */
  data class Refused(val reason: Reason, val detail: String) : ScrydexQuery

  /** The two cases that design 0005, Appendix E has a text for. */
  enum class Reason {
    /** A value has a character that Scrydex cannot search for: `"`, `*` or `\`. */
    Character,

    /** Scrydex cannot answer the query as a whole, or the game's search schema does not allow it. */
    Query,
  }
}
