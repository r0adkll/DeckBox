package app.deckbox.games.api

/** A piece of rules text. Design 0006, Appendix A. */
sealed interface TextPart {
  data class Plain(val text: String) : TextPart

  /** @property token drawn by the game's `ui` module, which has a generic symbol for one it does not know */
  data class Symbol(val token: String) : TextPart
}
