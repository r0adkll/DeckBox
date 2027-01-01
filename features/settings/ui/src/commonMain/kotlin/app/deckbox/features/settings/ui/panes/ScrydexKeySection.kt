package app.deckbox.features.settings.ui.panes

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import app.deckbox.features.settings.ui.CredentialField
import app.deckbox.features.settings.ui.ScrydexSettingsInfo
import app.deckbox.features.settings.ui.SettingsUiEvent.ScrydexEvent
import app.deckbox.features.settings.ui.composables.SecretFieldSetting
import app.deckbox.network.direct.CreditCosts
import app.deckbox.network.direct.KeyCheck
import app.deckbox.network.direct.ScrydexCredentials
import app.deckbox.network.direct.ScrydexKeyState
import deckbox.features.settings.ui.generated.resources.Res
import deckbox.features.settings.ui.generated.resources.scrydex_api_key
import deckbox.features.settings.ui.generated.resources.scrydex_api_key_missing
import deckbox.features.settings.ui.generated.resources.scrydex_cancel
import deckbox.features.settings.ui.generated.resources.scrydex_check_again
import deckbox.features.settings.ui.generated.resources.scrydex_not_accepted
import deckbox.features.settings.ui.generated.resources.scrydex_remove
import deckbox.features.settings.ui.generated.resources.scrydex_remove_key
import deckbox.features.settings.ui.generated.resources.scrydex_remove_title
import deckbox.features.settings.ui.generated.resources.scrydex_replace_key
import deckbox.features.settings.ui.generated.resources.scrydex_save
import deckbox.features.settings.ui.generated.resources.scrydex_team_id
import deckbox.features.settings.ui.generated.resources.scrydex_team_id_missing
import deckbox.features.settings.ui.generated.resources.scrydex_try_again
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/**
 * The status of the key, with the fields to enter one or the buttons for the one that is saved. Design 0005,
 * section 5 and Appendix E.
 */
@Composable
internal fun KeySection(info: ScrydexSettingsInfo, onEvent: (ScrydexEvent) -> Unit, modifier: Modifier = Modifier) {
  val key = info.key
  var isReplacing by remember { mutableStateOf(false) }
  var fields by remember { mutableStateOf(CredentialFields()) }
  var isConfirmingRemoval by remember { mutableStateOf(false) }
  val showsFields = isReplacing || (key == ScrydexKeyState.NoKey && !info.saving)
  val actions = if (showsFields) emptyList() else actionsFor(info)

  // The control that was used often goes away with its action. Then focus moves to the first one that is there now.
  val firstControl = remember { FocusRequester() }
  var movesFocus by remember { mutableStateOf(false) }
  LaunchedEffect(showsFields, fields, actions) {
    if (movesFocus) {
      movesFocus = false
      firstControl.requestFocus()
    }
  }

  Column(
    verticalArrangement = Arrangement.spacedBy(16.dp),
    modifier = modifier
      .fillMaxWidth()
      .padding(16.dp),
  ) {
    KeyStatus(info)
    if (showsFields) {
      CredentialForm(
        fields = fields,
        missingFields = info.missingFields,
        isKeyRejected = key is ScrydexKeyState.Saved && key.check == KeyCheck.NotAccepted,
        onSubmit = {
          val credentials = fields.credentials()
          onEvent(ScrydexEvent.Save(credentials))
          if (credentials.teamId.isNotEmpty() && credentials.apiKey.isNotEmpty()) {
            // New fields, since the old ones could bring the key back with undo
            fields = CredentialFields()
            isReplacing = false
            movesFocus = true
          }
        },
        onCancel = if (key == ScrydexKeyState.NoKey) {
          null
        } else {
          {
            fields = CredentialFields()
            isReplacing = false
            movesFocus = true
          }
        },
        firstField = firstControl,
      )
    } else {
      KeyActions(
        actions = actions,
        onAction = { action ->
          movesFocus = action != KeyAction.Remove
          when (action) {
            KeyAction.TryAgain -> onEvent(ScrydexEvent.TryAgain)
            KeyAction.Replace -> isReplacing = true
            KeyAction.Remove -> isConfirmingRemoval = true
            KeyAction.CheckAgain -> onEvent(ScrydexEvent.CheckAgain)
          }
        },
        firstAction = firstControl,
      )
    }
  }
  if (isConfirmingRemoval) {
    RemoveKeyDialog(
      onConfirm = {
        isConfirmingRemoval = false
        movesFocus = true
        onEvent(ScrydexEvent.RemoveKey)
      },
      onDismiss = { isConfirmingRemoval = false },
    )
  }
}

/** Focus starts on the button that changes nothing. */
@Composable
private fun RemoveKeyDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) {
  val cancel = remember { FocusRequester() }
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(stringResource(Res.string.scrydex_remove_title)) },
    confirmButton = {
      TextButton(onClick = onConfirm) { Text(stringResource(Res.string.scrydex_remove)) }
    },
    dismissButton = {
      TextButton(onClick = onDismiss, modifier = Modifier.focusRequester(cancel)) {
        Text(stringResource(Res.string.scrydex_cancel))
      }
      LaunchedEffect(Unit) { cancel.requestFocus() }
    },
  )
}

private enum class KeyAction { TryAgain, Replace, Remove, CheckAgain }

private fun actionsFor(info: ScrydexSettingsInfo): List<KeyAction> = buildList {
  val key = info.key
  if (key is ScrydexKeyState.Unreadable && key.canRetry && !info.saving) add(KeyAction.TryAgain)
  add(KeyAction.Replace)
  add(KeyAction.Remove)
  // Asking again about a key that was not accepted gives the same answer
  val canCheck = key is ScrydexKeyState.Saved && key.check != KeyCheck.Checking && key.check != KeyCheck.NotAccepted
  if (canCheck && !info.saving) add(KeyAction.CheckAgain)
}

@Composable
private fun KeyActions(actions: List<KeyAction>, onAction: (KeyAction) -> Unit, firstAction: FocusRequester) {
  FlowRow(
    horizontalArrangement = Arrangement.spacedBy(12.dp),
    verticalArrangement = Arrangement.spacedBy(4.dp),
  ) {
    actions.forEachIndexed { index, action ->
      key(action) {
        OutlinedButton(
          onClick = { onAction(action) },
          modifier = if (index == 0) Modifier.focusRequester(firstAction) else Modifier,
        ) {
          Text(
            when (action) {
              KeyAction.TryAgain -> stringResource(Res.string.scrydex_try_again)
              KeyAction.Replace -> stringResource(Res.string.scrydex_replace_key)
              KeyAction.Remove -> stringResource(Res.string.scrydex_remove_key)
              KeyAction.CheckAgain ->
                pluralStringResource(Res.plurals.scrydex_check_again, CreditCosts.KEY_CHECK, CreditCosts.KEY_CHECK)
            },
          )
        }
      }
    }
  }
}

/** What the user has typed. Kept out of saved state, so the key is never written to it. */
@Stable
private class CredentialFields {
  val teamId = TextFieldState()
  val apiKey = TextFieldState()
  var wasSubmitted by mutableStateOf(false)

  fun credentials() = ScrydexCredentials(teamId.text.trim().toString(), apiKey.text.trim().toString())
}

@Composable
private fun CredentialForm(
  fields: CredentialFields,
  missingFields: Set<CredentialField>,
  isKeyRejected: Boolean,
  onSubmit: () -> Unit,
  onCancel: (() -> Unit)?,
  firstField: FocusRequester,
) {
  val submit = {
    fields.wasSubmitted = true
    onSubmit()
  }
  val isMissing = { field: CredentialField, text: CharSequence ->
    fields.wasSubmitted && field in missingFields && text.isBlank()
  }
  val teamIdError = stringResource(Res.string.scrydex_team_id_missing)
    .takeIf { isMissing(CredentialField.TeamId, fields.teamId.text) }
  val apiKeyError = when {
    isMissing(CredentialField.ApiKey, fields.apiKey.text) -> stringResource(Res.string.scrydex_api_key_missing)
    isKeyRejected && fields.apiKey.text.isEmpty() -> stringResource(Res.string.scrydex_not_accepted)
    else -> null
  }

  Column(
    verticalArrangement = Arrangement.spacedBy(8.dp),
    modifier = Modifier.widthIn(max = 480.dp),
  ) {
    OutlinedTextField(
      state = fields.teamId,
      label = { Text(stringResource(Res.string.scrydex_team_id)) },
      isError = teamIdError != null,
      supportingText = teamIdError?.let { { Text(it) } },
      lineLimits = TextFieldLineLimits.SingleLine,
      keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Next),
      modifier = Modifier
        .fillMaxWidth()
        .focusRequester(firstField)
        .semantics { teamIdError?.let { error(it) } },
    )
    SecretFieldSetting(
      state = fields.apiKey,
      label = stringResource(Res.string.scrydex_api_key),
      error = apiKeyError,
      onSubmit = submit,
      modifier = Modifier.fillMaxWidth(),
    )
    FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
      Button(onClick = submit) { Text(stringResource(Res.string.scrydex_save)) }
      if (onCancel != null) {
        TextButton(onClick = onCancel) { Text(stringResource(Res.string.scrydex_cancel)) }
      }
    }
  }
}
