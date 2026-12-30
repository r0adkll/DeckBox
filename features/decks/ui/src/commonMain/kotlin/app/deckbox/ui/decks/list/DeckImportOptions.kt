package app.deckbox.ui.decks.list

import androidx.compose.runtime.Composable
import deckbox.features.decks.ui.generated.resources.Res
import deckbox.features.decks.ui.generated.resources.import_text
import org.jetbrains.compose.resources.stringResource

enum class DeckImportOptions(val text: @Composable () -> String) {
  Text({ stringResource(Res.string.import_text) }),
}
