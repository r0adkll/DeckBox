package app.deckbox.network.direct

/**
 * The team id and key of the user's Scrydex account. Design 0005, section 5.
 *
 * Neither may be logged, shown again or written anywhere but the secret store, so the text form hides both. This is
 * not a data class on purpose: its generated `toString()` would print them.
 */
class ScrydexCredentials(val teamId: String, val apiKey: String) {
  override fun toString(): String = "ScrydexCredentials(redacted)"
}
