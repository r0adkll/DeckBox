package app.deckbox.ui.pricing

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.unit.dp

/** The border of a control that has the keyboard's focus, or null. Material only tints it. Design 0004, section 7. */
@Composable
internal fun focusRing(interactionSource: InteractionSource): BorderStroke? {
  val isFocused by interactionSource.collectIsFocusedAsState()
  val isKeyboard = LocalInputModeManager.current.inputMode == InputMode.Keyboard
  return if (isFocused && isKeyboard) BorderStroke(3.dp, MaterialTheme.colorScheme.onSurface) else null
}
