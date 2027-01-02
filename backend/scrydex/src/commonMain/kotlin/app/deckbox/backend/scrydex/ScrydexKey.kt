package app.deckbox.backend.scrydex

/**
 * A Scrydex API key with the id of its team. Neither may be logged, so the text form hides both, and this is not a data
 * class.
 */
class ScrydexKey(val teamId: String, val apiKey: String) {

  /**
   * Whether both can be sent as headers. Scrydex cannot have issued one that cannot, and the exception that OkHttp
   * throws for it quotes it.
   */
  internal val canBeSent: Boolean
    get() = listOf(teamId, apiKey).all { text -> text.isNotEmpty() && text.all { it in '!'..'~' } }

  override fun toString(): String = "ScrydexKey(redacted)"
}

/**
 * Where the client gets the key. It is asked before every request, so a key that the user saves or removes counts from
 * the next one. The server always returns the same key. Design 0002, "Direct mode" (amendment 1, A3).
 */
fun interface ScrydexKeySource {
  /** The key to send, or null if there is none, in which case nothing is sent. */
  suspend fun key(): ScrydexKey?
}
