package app.deckbox.backend.contract.search

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * A search for cards: the body of the search route. The game and language are in the route. Design 0002, "Search" and
 * Appendix F.
 *
 * @property clauses a card must match all of them
 */
@Serializable
data class CardQuery(
  val text: TextMatch? = null,
  val clauses: List<Clause> = emptyList(),
  val sort: Sort = Sort.Release,
  val page: Int = 1,
)

/** A match on a card's name. Design 0002, "Search". */
@Serializable
data class TextMatch(
  val text: String,
  val mode: Mode,
) {
  @Serializable
  enum class Mode {
    @SerialName("contains")
    Contains,

    @SerialName("prefix")
    Prefix,

    @SerialName("exact")
    Exact,
  }
}

/**
 * One condition of a [CardQuery]. Design 0002, "Search".
 *
 * A `field` is the id of a [SearchField] in the game's [SearchSchema]. This type does not check a clause against the
 * schema; the server does.
 */
@Serializable
sealed interface Clause {

  /** Matches if any of the card's values for [field] is one of [values]. */
  @Serializable
  @SerialName("anyOf")
  data class AnyOf(val field: String, val values: List<String>) : Clause

  /** Matches if a number of the card's [field] is from [min] to [max], both included. A null bound is open. */
  @Serializable
  @SerialName("range")
  data class Range(val field: String, val min: Double? = null, val max: Double? = null) : Clause

  /** Matches if any of the card's values for [field] is [value]. */
  @Serializable
  @SerialName("equals")
  data class Equals(val field: String, val value: String) : Clause

  /** Matches the cards that [clause] does not. */
  @Serializable
  @SerialName("not")
  data class Not(val clause: Clause) : Clause
}

/**
 * The order of the results. Design 0002, "Search".
 *
 * GAP: the design does not say which way each one runs.
 */
@Serializable
enum class Sort {
  /** By the expansion's release date, then by the card's place in it. */
  @SerialName("release")
  Release,

  @SerialName("name")
  Name,

  /** By the card's place in its expansion. */
  @SerialName("number")
  Number,

  /** By the near-mint raw market price of the first priced variant, with unpriced cards last. */
  @SerialName("price")
  Price,
}
