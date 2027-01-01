package app.deckbox.common.compose.widgets

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import deckbox.common.compose.generated.resources.Res
import deckbox.common.compose.generated.resources.language_japanese
import org.jetbrains.compose.resources.stringResource

private val BadgeShape = RoundedCornerShape(4.dp)

/**
 * Says that a card is not in English, as "JA". Only for lists that can mix languages: decks, booster packs and
 * favorites. Design 0006, section 2 ("Badges").
 *
 * @param language a lower-case code, such as `ja`
 */
@Composable
fun LanguageBadge(language: String, modifier: Modifier = Modifier) {
  val name = languageName(language)
  Text(
    text = language.uppercase(),
    style = MaterialTheme.typography.labelMedium,
    fontWeight = FontWeight.Bold,
    color = MaterialTheme.colorScheme.onPrimaryContainer,
    modifier = modifier
      .clearAndSetSemantics { contentDescription = name }
      .background(MaterialTheme.colorScheme.primaryContainer, BadgeShape)
      .border(1.dp, MaterialTheme.colorScheme.primary, BadgeShape)
      .padding(horizontal = 6.dp, vertical = 2.dp),
  )
}

/** The name of a language in the language of the app. One without wording here is given by its code. */
@Composable
internal fun languageName(language: String): String = when (language) {
  "ja" -> stringResource(Res.string.language_japanese)
  else -> language.uppercase()
}
