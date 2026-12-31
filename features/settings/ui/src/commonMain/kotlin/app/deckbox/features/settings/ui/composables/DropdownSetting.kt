package app.deckbox.features.settings.ui.composables

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.Brightness6
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import app.deckbox.features.settings.api.ThemeMode
import deckbox.features.settings.ui.generated.resources.Res
import deckbox.features.settings.ui.generated.resources.setting_theme_dark
import deckbox.features.settings.ui.generated.resources.setting_theme_light
import deckbox.features.settings.ui.generated.resources.setting_theme_system
import deckbox.features.settings.ui.generated.resources.setting_theme_title
import org.jetbrains.compose.resources.stringResource

/** A setting with a few possible values, chosen from a menu. The whole row opens it. */
@Composable
internal fun <T> DropdownSetting(
  value: T,
  values: List<T>,
  onValueChange: (T) -> Unit,
  headlineContent: @Composable () -> Unit,
  itemText: @Composable (T) -> Unit,
  modifier: Modifier = Modifier,
  supportingContent: (@Composable () -> Unit)? = null,
  itemIcon: (@Composable (T) -> Unit)? = null,
) {
  var isExpanded by remember { mutableStateOf(false) }
  SettingListItem(
    headlineContent = headlineContent,
    supportingContent = supportingContent,
    trailingContent = {
      Box {
        SelectedOption {
          itemIcon?.invoke(value)
          itemText(value)
        }
        DropdownMenu(
          expanded = isExpanded,
          onDismissRequest = { isExpanded = false },
        ) {
          for (option in values) {
            DropdownMenuItem(
              leadingIcon = itemIcon?.let { icon -> { icon(option) } },
              text = { itemText(option) },
              onClick = {
                onValueChange(option)
                isExpanded = false
              },
            )
          }
        }
      }
    },
    modifier = modifier.clickable(role = Role.DropdownList) { isExpanded = true },
  )
}

@Composable
private fun SelectedOption(content: @Composable () -> Unit) {
  Row(
    modifier = Modifier
      .border(1.dp, MaterialTheme.colorScheme.primary, MaterialTheme.shapes.small)
      .padding(horizontal = 12.dp, vertical = 8.dp),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.primary) {
      ProvideTextStyle(MaterialTheme.typography.titleSmall, content)
      Icon(Icons.Rounded.ArrowDropDown, contentDescription = null)
    }
  }
}

@Composable
internal fun ThemeModeSetting(
  themeMode: ThemeMode,
  onThemeModeChange: (ThemeMode) -> Unit,
  modifier: Modifier = Modifier,
) {
  DropdownSetting(
    value = themeMode,
    values = ThemeMode.entries,
    onValueChange = onThemeModeChange,
    headlineContent = { Text(stringResource(Res.string.setting_theme_title)) },
    itemText = { mode ->
      Text(
        stringResource(
          when (mode) {
            ThemeMode.System -> Res.string.setting_theme_system
            ThemeMode.Light -> Res.string.setting_theme_light
            ThemeMode.Dark -> Res.string.setting_theme_dark
          },
        ),
      )
    },
    itemIcon = { mode ->
      Icon(
        when (mode) {
          ThemeMode.System -> Icons.Rounded.Brightness6
          ThemeMode.Light -> Icons.Rounded.LightMode
          ThemeMode.Dark -> Icons.Rounded.DarkMode
        },
        contentDescription = null,
      )
    },
    modifier = modifier,
  )
}
