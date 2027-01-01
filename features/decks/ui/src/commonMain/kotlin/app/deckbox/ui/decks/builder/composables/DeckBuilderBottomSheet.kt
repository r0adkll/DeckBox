package app.deckbox.ui.decks.builder.composables

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Subject
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import app.deckbox.common.compose.widgets.CatalogNotice
import app.deckbox.common.compose.widgets.builder.composables.BuilderTextField
import app.deckbox.ui.decks.builder.DeckBuilderUiEvent
import app.deckbox.ui.decks.builder.DeckBuilderUiState
import app.deckbox.ui.pricing.ValueSummary
import deckbox.features.decks.ui.generated.resources.Res
import deckbox.features.decks.ui.generated.resources.deck_builder_description
import deckbox.features.decks.ui.generated.resources.deck_builder_only_collection
import deckbox.features.decks.ui.generated.resources.deck_builder_value
import org.jetbrains.compose.resources.stringResource

@Suppress("DEPRECATION") // ListItem: its replacement lays items out differently
@Composable
internal fun ColumnScope.DeckBuilderBottomSheet(
  state: DeckBuilderUiState,
) {
  val deck = state.session.deckOrNull()
  var descriptionValue by remember(deck != null) { mutableStateOf(TextFieldValue(deck?.description.orEmpty())) }
  BuilderTextField(
    icon = { Icon(Icons.AutoMirrored.Rounded.Subject, contentDescription = null) },
  ) {
    TextField(
      value = descriptionValue,
      onValueChange = { value ->
        // Also called when only the cursor moves
        val isEdited = value.text != descriptionValue.text
        descriptionValue = value
        if (isEdited) state.eventSink(DeckBuilderUiEvent.EditDescription(value.text))
      },
      placeholder = { Text(stringResource(Res.string.deck_builder_description)) },
      minLines = 3,
      keyboardOptions = KeyboardOptions(
        keyboardType = KeyboardType.Text,
        imeAction = ImeAction.Done,
      ),
      modifier = Modifier.fillMaxWidth(),
    )
  }

  Spacer(Modifier.height(16.dp))
  HorizontalDivider()

  // Does nothing yet, as before: filtering inside a deck is not built
  var collectionMode by remember { mutableStateOf(false) }
  ListItem(
    headlineContent = { Text(stringResource(Res.string.deck_builder_only_collection)) },
    trailingContent = { Switch(checked = collectionMode, onCheckedChange = { collectionMode = it }) },
  )

  if (deck != null) {
    val onOpenSettings = { state.eventSink(DeckBuilderUiEvent.OpenDirectModeSettings) }
      .takeIf { state.catalog.canOpenSettings }
    ValueSummary(
      title = stringResource(Res.string.deck_builder_value),
      state = state.value,
      onRetry = { state.eventSink(DeckBuilderUiEvent.RetryValue) },
      onRefresh = { state.eventSink(DeckBuilderUiEvent.RefreshValue) },
      onOpenSettings = onOpenSettings,
      connectScrydex = { state.catalog.blocked?.let { CatalogNotice(it, onOpenSettings, onRefresh = {}) } },
      modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
    )
  }
}
