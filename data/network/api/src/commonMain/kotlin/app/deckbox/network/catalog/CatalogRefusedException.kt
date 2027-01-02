package app.deckbox.network.catalog

import app.deckbox.network.direct.DailyCreditLimitReachedException

/**
 * A request that cannot succeed however often it is sent, so no screen offers to repeat it. Any other failure of a
 * [CatalogApi] can be tried again. Design 0002, "Direct mode", and design 0005, Appendix E.
 *
 * Only direct mode fails with it. The message is for a log, and must not contain what the user typed.
 */
sealed class CatalogRefusedException(message: String) : Exception(message)

/**
 * A text of a [search][CatalogApi.searchCards] has a character that cannot be searched for: `"`, `*` or `\`. It was not
 * sent, and cost nothing.
 */
class UnsearchableTextException : CatalogRefusedException("The text has a character that cannot be searched for")

/**
 * A [search][CatalogApi.searchCards] that Scrydex rejected with a `400`, or that is known not to work and was not sent.
 */
class UnsupportedSearchException : CatalogRefusedException("The catalog cannot answer this search")

/** Scrydex rejected a request that is not a search, with a `400`, or it is known not to work and was not sent. */
class RequestRejectedException : CatalogRefusedException("The catalog rejected this request")

/** Whether a call failed only because requests were blocked. It was not sent, so it cost nothing. */
val Throwable.isCatalogBlocked: Boolean
  get() = this is CatalogUnavailableException ||
    this is NoScrydexKeyException ||
    this is DailyCreditLimitReachedException
