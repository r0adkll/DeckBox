package app.deckbox.common.compose.widgets

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import deckbox.common.compose.generated.resources.Res
import deckbox.common.compose.generated.resources.language_scope
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import org.jetbrains.compose.resources.stringResource

/**
 * The language that Browse, Expansions and the card picker show cards in. Design 0006, section 2 ("Scope").
 *
 * @property languages lower-case codes of the languages to choose from, more than one
 * @property selected one of [languages]
 */
@Immutable
data class LanguageScope(val languages: ImmutableList<String>, val selected: String) {
  companion object {
    /** Null when there is nothing to choose, because only one language is [enabled]. */
    fun of(enabled: Set<String>, selected: String): LanguageScope? =
      if (enabled.size > 1) LanguageScope(enabled.toImmutableList(), selected) else null
  }
}

/** Chooses the language of a [LanguageScope]. Design 0006, sections 2 and 8. */
@Composable
fun LanguageScopeSwitch(scope: LanguageScope, onLanguageChange: (String) -> Unit, modifier: Modifier = Modifier) {
  ChoiceSwitch(
    name = stringResource(Res.string.language_scope),
    options = scope.languages,
    selected = scope.selected,
    onSelect = onLanguageChange,
    label = { printedText(ownNameOf(it), it) },
    modifier = modifier,
  )
}

/** What a language calls itself, which is the same in every language of the app. */
private fun ownNameOf(language: String): String = when (language) {
  "en" -> "English"
  "ja" -> "日本語"
  else -> language.uppercase()
}
