package app.deckbox.backend.contract.search

/**
 * What can be searched in one game. The server validates a [CardQuery] against it, direct mode renders from it and the
 * app draws its filters from it. Design 0002, "Search" and Appendix F.
 *
 * It ships in each build and is not sent, so it is not serialised.
 *
 * @property game the game's slug, as in the routes
 */
data class SearchSchema(
  val game: String,
  val fields: List<SearchField>,
)

/**
 * A field that a [Clause] can name. Design 0002, "Search" and Appendix F.
 *
 * @property operators the clauses that can name the field; [Operator.Not] means that they can be negated
 * @property numeric whether a [FieldKind.Range] field holds numbers
 * @property options the bundled values of a choice field, as canonical English. They are what a filter offers, not a
 * limit: a query may name another value. Empty when there is no bundled list, as for expansions.
 * @property min the lower end of the range a filter offers for a [FieldKind.Range] field. Not a limit on a
 * [Clause.Range]. Null when the schema states no bound, and on every other kind of field
 * @property max the upper end, as [min]
 */
data class SearchField(
  val id: String,
  val kind: FieldKind,
  val operators: Set<Operator>,
  val numeric: Boolean = false,
  val options: List<String> = emptyList(),
  val min: Double? = null,
  val max: Double? = null,
)

/** What a [SearchField] holds. Design 0002, "Search". */
enum class FieldKind {
  /** A card has at most one value. */
  Choice,

  /** A card can have several values. */
  MultiChoice,

  /** A value that is compared, not picked. */
  Range,

  /** Free text. */
  Text,
}

/** The kinds of [Clause]. Design 0002, "Search". */
enum class Operator { AnyOf, Range, Equals, Contains, Not }
