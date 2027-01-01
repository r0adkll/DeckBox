package app.deckbox.features.settings.ui.composables

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.TextObfuscationMode
import androidx.compose.material3.OutlinedSecureTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.editableText
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.inputText
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import deckbox.features.settings.ui.generated.resources.Res
import deckbox.features.settings.ui.generated.resources.scrydex_hide
import deckbox.features.settings.ui.generated.resources.scrydex_hide_content_description
import deckbox.features.settings.ui.generated.resources.scrydex_show
import deckbox.features.settings.ui.generated.resources.scrydex_show_content_description
import org.jetbrains.compose.resources.stringResource

/**
 * A field for a secret, with a button to show what is typed. It cannot be copied or cut.
 *
 * @param state must not be in saved state
 */
@Composable
internal fun SecretFieldSetting(
  state: TextFieldState,
  label: String,
  error: String?,
  onSubmit: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var isShown by remember(state) { mutableStateOf(false) }
  OutlinedSecureTextField(
    state = state,
    label = { Text(label) },
    isError = error != null,
    supportingText = error?.let { { Text(it) } },
    textObfuscationMode = if (isShown) TextObfuscationMode.Visible else TextObfuscationMode.Hidden,
    trailingIcon = {
      val description = stringResource(
        if (isShown) Res.string.scrydex_hide_content_description else Res.string.scrydex_show_content_description,
      )
      TextButton(
        onClick = { isShown = !isShown },
        modifier = Modifier
          .padding(horizontal = 4.dp)
          .semantics { contentDescription = description },
      ) {
        Text(stringResource(if (isShown) Res.string.scrydex_hide else Res.string.scrydex_show))
      }
    },
    keyboardOptions = KeyboardOptions(
      autoCorrectEnabled = false,
      keyboardType = KeyboardType.Password,
      imeAction = ImeAction.Done,
    ),
    onKeyboardAction = { onSubmit() },
    modifier = modifier.semantics {
      if (error != null) error(error)
      // Masking changes only what is drawn. Without this, assistive technology could read the secret.
      if (!isShown) {
        val mask = AnnotatedString("•".repeat(state.text.length))
        inputText = mask
        editableText = mask
      }
    },
  )
}
