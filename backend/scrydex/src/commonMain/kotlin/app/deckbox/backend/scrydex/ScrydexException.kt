package app.deckbox.backend.scrydex

/**
 * Why a call of [ScrydexApi] failed. It never holds the text of an answer or of another exception, which could contain
 * the key, and so it has no cause.
 *
 * @property credits what the answer says it cost: a failed request usually costs a credit. Null without an answer.
 */
sealed class ScrydexException(
  message: String,
  val credits: ScrydexCredits? = null,
) : Exception(message) {

  /** The [ScrydexKeySource] has no key, or could not read it. Nothing was sent. */
  class NoKey : ScrydexException("There is no Scrydex key")

  /** The client was asked for something that Scrydex cannot answer. Nothing was sent. */
  class Refused(reason: String) : ScrydexException("Not sent: $reason")

  /**
   * Scrydex did not accept the key, the team id or both (`401`), and does not say which. Without [credits] the key
   * could not be sent as a header, and nothing was.
   */
  class NotAccepted(credits: ScrydexCredits?) : ScrydexException("Scrydex did not accept the key and team id", credits)

  /** The account's overage cap is reached: `403` with the code `CREDIT_CAP_HIT`. From the docs, never seen. */
  class CreditCapReached(credits: ScrydexCredits) : ScrydexException("Scrydex's credit cap is reached", credits)

  /**
   * Too many requests: `429`. From the docs, never seen.
   *
   * @property limit `x-ratelimit-limit`
   * @property remaining `x-ratelimit-remaining`
   * @property reset `x-ratelimit-reset` as sent. The docs do not say whether it is a time or a number of seconds.
   */
  class RateLimited(
    credits: ScrydexCredits,
    val limit: Int?,
    val remaining: Int?,
    val reset: Long?,
  ) : ScrydexException("Too many requests to Scrydex", credits)

  /** `404` */
  class NotFound(credits: ScrydexCredits) : ScrydexException("Scrydex did not find it", credits)

  /**
   * Any other status but `200`.
   *
   * @property code Scrydex's name for the error, such as `bad_query`, if it sent one
   */
  class Rejected(
    credits: ScrydexCredits,
    val status: Int,
    val code: String?,
  ) : ScrydexException("Scrydex answered $status" + code?.let { " ($it)" }.orEmpty(), credits)

  /**
   * A `200` of which the body did not arrive in full. Any other status is told by its own case, also without a body.
   *
   * @property reason the name of the exception's class
   */
  class Incomplete(
    credits: ScrydexCredits,
    val reason: String,
  ) : ScrydexException("Scrydex's answer broke off: $reason", credits)

  /** A `200` that is not what the client expects. */
  class Unreadable(credits: ScrydexCredits) : ScrydexException("Scrydex's answer could not be read", credits)

  /**
   * No connection was made, or it broke before the request was written to it, so the request cost nothing.
   *
   * @property reason the name of the exception's class
   */
  class Unreachable(val reason: String) : ScrydexException("Could not connect to Scrydex: $reason")

  /**
   * No answer came. The request may have been sent, and then cost what it costs.
   *
   * @property reason the name of the exception's class
   */
  class NoAnswer(val reason: String) : ScrydexException("No answer from Scrydex: $reason")
}
