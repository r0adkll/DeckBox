package app.deckbox.network.catalog

/**
 * Supplies the token that proves to the backend that a request comes from a DeckBox app. Each platform implements it.
 * Design 0002, "Abuse protection".
 */
interface AttestationTokenProvider {

  /** The token to send with a request, or null when there is none. */
  suspend fun getToken(): String?
}
