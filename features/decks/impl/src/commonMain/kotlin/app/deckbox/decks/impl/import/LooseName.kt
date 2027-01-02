package app.deckbox.decks.impl.import

/**
 * A card's name as it is compared with the name in a line of deck text: without case, accents, extra spaces and a part
 * in parentheses at the end, such as "Boss's Orders (Cyrus)". Design 0006, section 2.
 */
internal fun looseName(name: String): String {
  val folded = buildString {
    name.lowercase().forEach { char ->
      // An accent can also be a mark of its own after the letter. The marks of Japanese kana are not in this range.
      if (char !in CombiningAccents) append(Unaccented[char] ?: char)
    }
  }
  return folded.replace(TrailingParentheses, "").split(Whitespace).filter { it.isNotEmpty() }.joinToString(" ")
}

private val CombiningAccents = '\u0300'..'\u036F'

/** The accented Latin letters in lower case. Common code has no Unicode decomposition. */
private val Unaccented: Map<Char, Char> = listOf(
  'a' to "àáâãäåāăą",
  'c' to "çćĉċč",
  'd' to "ď",
  'e' to "èéêëēĕėęě",
  'g' to "ĝğġģ",
  'h' to "ĥ",
  'i' to "ìíîïĩīĭį",
  'j' to "ĵ",
  'k' to "ķ",
  'l' to "ĺļľ",
  'n' to "ñńņň",
  'o' to "òóôõöōŏő",
  'r' to "ŕŗř",
  's' to "śŝşš",
  't' to "ţť",
  'u' to "ùúûüũūŭůűų",
  'w' to "ŵ",
  'y' to "ýÿŷ",
  'z' to "źżž",
).flatMap { (plain, accented) -> accented.map { it to plain } }.toMap()

/** Only at the end, and not when it is the whole name. */
private val TrailingParentheses = "(?<=\\S)\\s*\\([^()]*\\)\\s*$".toRegex()

private val Whitespace = "\\s+".toRegex()
