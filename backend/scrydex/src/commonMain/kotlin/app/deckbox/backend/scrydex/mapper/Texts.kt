package app.deckbox.backend.scrydex.mapper

private val Spaces = " {2,}".toRegex()
private val Entity = "&(#[0-9]{1,7}|#[xX][0-9a-fA-F]{1,6}|[a-zA-Z]+);".toRegex()
private val NamedEntities = mapOf(
  "amp" to "&",
  "lt" to "<",
  "gt" to ">",
  "quot" to "\"",
  "apos" to "'",
  "nbsp" to " ",
  "eacute" to "é",
  "times" to "×",
)

/** This text, or null if there is nothing in it. */
internal fun String?.orNullIfBlank(): String? = takeUnless { it.isNullOrBlank() }

/** This text with its HTML entities decoded, once. One that is not known stays as it is. */
internal fun String.decoded(): String =
  if ('&' !in this) this else Entity.replace(this) { decodeEntity(it.groupValues[1]) ?: it.value }

/** [decoded], or null if there is nothing in it. */
internal fun String?.text(): String? = this?.decoded().orNullIfBlank()

/** A name as it is shown and compared: [decoded], trimmed and without double spaces. Design 0001, section 3. */
internal fun String.tidied(): String = decoded().trim().replace(Spaces, " ")

/** [tidied], or null if there is nothing in it. */
internal fun String?.name(): String? = this?.tidied().orNullIfBlank()

private fun decodeEntity(entity: String): String? {
  if (!entity.startsWith("#")) return NamedEntities[entity]
  val code = if (entity[1] in "xX") entity.drop(2).toInt(16) else entity.drop(1).toInt()
  // Characters beyond these take two chars, and no text of a card has been seen with one
  return code.takeIf { it in 1..0xFFFF && it !in 0xD800..0xDFFF }?.toChar()?.toString()
}
