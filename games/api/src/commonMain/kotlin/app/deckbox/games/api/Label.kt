package app.deckbox.games.api

/**
 * Wording of a game, which its `ui` module resolves. Design 0006, section 3.
 *
 * @property args the values the text needs, in the order the key documents: a name as text, or a number in decimal
 * digits. An argument is never another key or part of a sentence
 */
data class Label(
  val key: String,
  val args: List<String> = emptyList(),
)
