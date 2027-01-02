package app.deckbox.network.catalog

import app.deckbox.core.catalog.askedByUser

/**
 * The failures that the user has paid for. In direct mode a [CatalogApi] returns such a failure again and sends
 * nothing, until it is forgotten here, the call is [askedByUser], a key is saved or the app restarts. Design 0002,
 * amendment 8, A2.
 */
interface ChargedFailures {

  /**
   * Lets the request that ended with [failure] be sent again. Call it when the user taps *Retry*, with the failure that
   * the screen shows, and then make the call again. Any other failure changes nothing.
   */
  fun forget(failure: Throwable)
}

/** For where no request costs the user anything. */
object NoChargedFailures : ChargedFailures {
  override fun forget(failure: Throwable) = Unit
}

/**
 * A call failed with [cause] and was charged, so it is among the [ChargedFailures].
 *
 * @property request which one it was. It means something only to the [ChargedFailures], and can hold what the user
 * typed, so it is not for a log
 */
class ChargedFailureException(
  val request: RequestToken,
  override val cause: Exception,
) : Exception(cause.message, cause)

/** Equal for the same request. */
interface RequestToken
