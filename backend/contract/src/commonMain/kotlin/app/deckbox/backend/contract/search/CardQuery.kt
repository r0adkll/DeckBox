package app.deckbox.backend.contract.search

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * A search for cards: the body of the search route. The game and language are in the route. Design 0002, "Search" and
 * Appendix F.
 *
 * @property clauses a card must match all of them
 * @property descending which way [sort] runs; null is the sort's own default. See [isDescending]
 */
@Serializable
data class CardQuery(
  val text: TextMatch? = null,
  val clauses: List<Clause> = emptyList(),
  val sort: Sort = Sort.Release,
  val descending: Boolean? = null,
  val page: Int = 1,
) {
  /** The direction the results run in: [descending], or the default of [sort] when it is null. Not sent. */
  val isDescending: Boolean get() = descending ?: sort.descendingByDefault
}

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

  /**
   * Matches if any of the card's values for [field] contains [value], ignoring case. The value is literal, so wildcard
   * characters in it stand for themselves. A blank value is rejected by the server.
   */
  @Serializable
  @SerialName("contains")
  data class Contains(val field: String, val value: String) : Clause

  /** Matches the cards that [clause] does not. */
  @Serializable
  @SerialName("not")
  data class Not(val clause: Clause) : Clause
}

/**
 * The order of the results. Design 0002, "Search".
 *
 * [CardQuery.descending] reverses the first key of a sort only: cards that tie on it stay in ascending order, and cards
 * with no value for it stay last.
 *
 * @property descendingByDefault the direction when the query states none. It is not sent, and is part of `/v1`, so it
 * must not change once shipped
 */
@Serializable
enum class Sort(val descendingByDefault: Boolean) {
  /** By the expansion's release date, then by the card's place in it. Newest first by default. */
  @SerialName("release")
  Release(descendingByDefault = true),

  /** A to Z by default. */
  @SerialName("name")
  Name(descendingByDefault = false),

  /** By the card's place in its expansion. Ascending by default. */
  @SerialName("number")
  Number(descendingByDefault = false),

  /**
   * By the near-mint raw market price of the first priced variant, with unpriced cards last. Highest first by default.
   */
  @SerialName("price")
  Price(descendingByDefault = true),
}
