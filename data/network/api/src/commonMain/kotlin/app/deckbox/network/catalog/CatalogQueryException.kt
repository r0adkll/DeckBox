package app.deckbox.network.catalog

/**
 * This search cannot be made, and would fail in the same way again, so there is no point in a retry. Design 0005,
 * Appendix E, "Requests that are not sent".
 */
class CatalogQueryException(val reason: Reason) : Exception("This search cannot be made: $reason") {

  enum class Reason {
    /** The text has a character that cannot be searched for: `"`, `*` or `\`. Nothing was sent. */
    Character,

    /** The source cannot answer such a search, or has rejected it. */
    Query,
  }
}
