package app.deckbox.common.compose.format

import java.util.Locale

internal fun formattingLocale(languageTag: String?): Locale =
  languageTag?.let(Locale::forLanguageTag) ?: Locale.getDefault(Locale.Category.FORMAT)
