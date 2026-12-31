package app.deckbox.features.settings.ui.composables

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/** The title of a group of settings. */
@Composable
internal fun Header(title: String, modifier: Modifier = Modifier) {
  Text(
    text = title,
    style = MaterialTheme.typography.labelLarge,
    fontWeight = FontWeight.SemiBold,
    color = MaterialTheme.colorScheme.primary,
    modifier = modifier
      .semantics { heading() }
      .padding(16.dp),
  )
}

/** The row every setting is drawn with. On its own it is a setting that cannot change. */
@Suppress("DEPRECATION") // ListItem: its replacement lays items out differently
@Composable
internal fun SettingListItem(
  headlineContent: @Composable () -> Unit,
  modifier: Modifier = Modifier,
  supportingContent: (@Composable () -> Unit)? = null,
  leadingContent: (@Composable () -> Unit)? = null,
  trailingContent: (@Composable () -> Unit)? = null,
) {
  ListItem(
    headlineContent = headlineContent,
    modifier = modifier.semantics(mergeDescendants = true) {},
    supportingContent = supportingContent,
    leadingContent = leadingContent,
    trailingContent = trailingContent,
    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
  )
}

/** A setting that does something when chosen, such as opening a link. */
@Composable
internal fun ActionSetting(
  headlineContent: @Composable () -> Unit,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  supportingContent: (@Composable () -> Unit)? = null,
  leadingContent: (@Composable () -> Unit)? = null,
  trailingContent: (@Composable () -> Unit)? = null,
) {
  SettingListItem(
    headlineContent = headlineContent,
    supportingContent = supportingContent,
    leadingContent = leadingContent,
    trailingContent = trailingContent,
    modifier = modifier.clickable(role = Role.Button, onClick = onClick),
  )
}

/** A setting that is on or off. The whole row is the switch, so it is one stop for a keyboard or screen reader. */
@Composable
internal fun SwitchSetting(
  value: Boolean,
  onValueChange: (Boolean) -> Unit,
  headlineContent: @Composable () -> Unit,
  modifier: Modifier = Modifier,
  supportingContent: (@Composable () -> Unit)? = null,
  leadingContent: (@Composable () -> Unit)? = null,
) {
  SettingListItem(
    headlineContent = headlineContent,
    supportingContent = supportingContent,
    leadingContent = leadingContent,
    trailingContent = { Switch(checked = value, onCheckedChange = null) },
    modifier = modifier.toggleable(value = value, role = Role.Switch, onValueChange = onValueChange),
  )
}
