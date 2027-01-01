package app.deckbox.ui.decks.list.composables

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import deckbox.features.decks.ui.generated.resources.Res
import deckbox.features.decks.ui.generated.resources.export_warning_cancel
import deckbox.features.decks.ui.generated.resources.export_warning_confirm
import deckbox.features.decks.ui.generated.resources.export_warning_text
import deckbox.features.decks.ui.generated.resources.export_warning_title
import org.jetbrains.compose.resources.stringResource

/** Shown before a deck with Japanese cards is exported as text. Design 0006, section 2 ("Deck text export"). */
@Composable
internal fun TextExportWarning(onConfirm: () -> Unit, onDismiss: () -> Unit) {
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(stringResource(Res.string.export_warning_title)) },
    text = { Text(stringResource(Res.string.export_warning_text)) },
    confirmButton = {
      TextButton(onClick = onConfirm) { Text(stringResource(Res.string.export_warning_confirm)) }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text(stringResource(Res.string.export_warning_cancel)) }
    },
  )
}
