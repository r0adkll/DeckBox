package app.deckbox.ui.decks.importer.util

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle

/** Styles the parts of a [line] of a deck list that starts at [lineOffset]. */
fun AnnotatedString.Builder.addStyleCardSpec(
  lineOffset: Int,
  line: String,
  countStyle: SpanStyle? = null,
  nameStyle: SpanStyle? = null,
  expansionStyle: SpanStyle? = null,
  numberStyle: SpanStyle? = null,
) {
  val parts = PartRegex.findAll(line).map { it.range }.toList()
    // The line can be a list item
    .let { if (it.isNotEmpty() && line.substring(it.first()) == "*") it.drop(1) else it }
  if (parts.size < 3) return // The line is incorrectly formed, abandon

  fun style(style: SpanStyle?, first: IntRange, last: IntRange = first) {
    if (style != null) addStyle(style, lineOffset + first.first, lineOffset + last.last + 1)
  }

  style(countStyle, parts.first())
  if (parts.size > 3) style(nameStyle, parts[1], parts[parts.size - 3])
  style(expansionStyle, parts[parts.size - 2])
  style(numberStyle, parts.last())
}

private val PartRegex = "\\S+".toRegex()
