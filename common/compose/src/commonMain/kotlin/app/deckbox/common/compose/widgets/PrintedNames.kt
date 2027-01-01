package app.deckbox.common.compose.widgets

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsPropertyReceiver
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.text.withStyle
import app.deckbox.core.cards.Card
import app.deckbox.core.cards.Expansion
import app.deckbox.features.settings.api.GameSettings.Companion.ENGLISH
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * Text that is printed in [language], a lower-case code such as `ja`. It is tagged with its language unless that is
 * English, so that screen readers pronounce it and the right glyphs are chosen. Design 0006, section 8.
 */
fun printedText(text: String, language: String): AnnotatedString = buildAnnotatedString {
  appendPrinted(text, language)
}

/** Appends [text] as [printedText] does. */
fun AnnotatedString.Builder.appendPrinted(text: String, language: String) {
  if (language == ENGLISH) {
    append(text)
  } else {
    withStyle(SpanStyle(localeList = LocaleList(language))) { append(text) }
  }
}

/** The name to show beside the printed one. Null for a card in English, and when no English name is known. */
val Card.englishNameBeside: String? get() = englishNameBeside(name, nameEn, language)

/** The same for an expansion. */
val Expansion.englishNameBeside: String? get() = englishNameBeside(name, nameEn, language)

internal fun englishNameBeside(name: String, nameEn: String?, language: String): String? =
  nameEn?.takeIf { language != ENGLISH && it.isNotBlank() && it != name }

/** The printed name and then the English one, to describe an image of the card to a screen reader. */
fun Card.spokenName(): AnnotatedString = spokenName(name, nameEn, language)

/** The same for a card of which only these are known. */
fun spokenName(name: String, nameEn: String?, language: String): AnnotatedString = buildAnnotatedString {
  appendPrinted(name, language)
  englishNameBeside(name, nameEn, language)?.let { append(", $it") }
}

/** [resource] with [name] as its one argument, where [name] keeps its language. */
@Composable
fun stringResourceOfName(resource: StringResource, name: AnnotatedString): AnnotatedString {
  val text = stringResource(resource, name.text)
  val start = text.indexOf(name.text)
  if (start < 0) return AnnotatedString(text)
  return buildAnnotatedString {
    append(text.substring(0, start))
    append(name)
    append(text.substring(start + name.length))
  }
}

/** Describes an image or icon. A content description cannot have a language, so one that needs it is given as text. */
fun Modifier.description(description: AnnotatedString): Modifier = semantics { describe(description) }

/** What [Modifier.description] sets, for a node that has other semantics too. */
fun SemanticsPropertyReceiver.describe(description: AnnotatedString) {
  if (description.spanStyles.isEmpty()) contentDescription = description.text else text = description
}
