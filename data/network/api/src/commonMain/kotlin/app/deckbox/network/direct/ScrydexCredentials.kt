package app.deckbox.network.direct

/**
 * The team id and key of the user's Scrydex account. Design 0005, section 5.
 *
 * Neither may be logged, shown again or written anywhere but the secret store, so the text form hides both. This is
 * not a data class on purpose: its generated `toString()` would print them.
 */
class ScrydexCredentials(val teamId: String, val apiKey: String) {

  /**
   * The last four characters of the key, the only part that may be shown. Empty for a key of fewer than 12 characters,
   * of which they would give away more than a third.
   */
  val keyHint: String get() = if (apiKey.length < MIN_LENGTH_FOR_HINT) "" else apiKey.takeLast(HINT_LENGTH)

  override fun toString(): String = "ScrydexCredentials(redacted)"

  private companion object {
    const val HINT_LENGTH = 4
    const val MIN_LENGTH_FOR_HINT = 12
  }
}
