package app.deckbox.games.pokemon.impl

import app.deckbox.games.api.TextPart

/** The letters that stand for an energy type in rules text. The values are the types of the search schema. */
private val EnergyLetters: Map<String, String> = mapOf(
  "C" to "Colorless",
  "D" to "Darkness",
  "N" to "Dragon",
  "Y" to "Fairy",
  "F" to "Fighting",
  "R" to "Fire",
  "G" to "Grass",
  "L" to "Lightning",
  "M" to "Metal",
  "P" to "Psychic",
  "W" to "Water",
)

private val EnergyTypes: Set<String> = EnergyLetters.values.toSet()

// GAP: how Scrydex writes a symbol in Pokémon text is not documented. These are the two usual notations, `{R}` and
// `[R]`, and wait for a check against real responses.
private val Bracketed = "\\{([A-Za-z]+)\\}|\\[([A-Za-z]+)\\]".toRegex()

/**
 * Reads a bracketed energy letter or type name as the symbol of that type. Another single capital letter is a symbol
 * too, which is drawn generically. Any other bracketed text is left as it is.
 */
internal fun parsePokemonText(text: String): List<TextPart> = buildList {
  var plainFrom = 0
  Bracketed.findAll(text).forEach { match ->
    val token = symbolToken(match.value.substring(1, match.value.length - 1)) ?: return@forEach
    if (match.range.first > plainFrom) add(TextPart.Plain(text.substring(plainFrom, match.range.first)))
    add(TextPart.Symbol(token))
    plainFrom = match.range.last + 1
  }
  if (plainFrom < text.length) add(TextPart.Plain(text.substring(plainFrom)))
}

private fun symbolToken(content: String): String? = when {
  content in EnergyTypes -> content
  content.length == 1 && content.single().isUpperCase() -> EnergyLetters[content] ?: content
  else -> null
}
