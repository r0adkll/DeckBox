package app.deckbox.features.cards.api.catalog

import app.deckbox.backend.contract.search.CardQuery
import app.deckbox.core.cards.ExpansionKey
import app.deckbox.core.catalog.Freshness
import app.deckbox.core.games.Game

/** A list of cards that is fetched and stored in pages. */
sealed interface CardListing {

  /** Every card of an expansion, in the order the API gives them. */
  data class OfExpansion(val expansion: ExpansionKey) : CardListing

  /**
   * The cards that match a search. Two searches that mean the same share their stored pages.
   *
   * @property language a lower-case code, such as `en` or `ja`
   * @property query its page is ignored
   */
  data class Search(val game: Game, val language: String, val query: CardQuery) : CardListing
}

/**
 * What is stored of a [CardListing].
 *
 * @property totalCount how many cards all its pages have, stored or not
 * @property freshness of its oldest page
 * @property storedPages how many of its pages are stored. In direct mode a refresh fetches no more than these
 */
data class StoredListing(val totalCount: Int, val freshness: Freshness, val storedPages: Int)
