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
        OptionsMenu(
          isExpanded = isExpanded,
          onDismiss = { isExpanded = false },
          values = values,
          onValueChange = onValueChange,
          itemText = itemText,
          itemIcon = itemIcon,
        )
      }
    },
    modifier = modifier.clickable(role = Role.DropdownList) { isExpanded = true },
  )
}

/** A [DropdownSetting] whose values are too long to stand beside the title, so the chosen one is below it. */
@Composable
internal fun <T> LongDropdownSetting(
  value: T,
  values: List<T>,
  onValueChange: (T) -> Unit,
  headlineContent: @Composable () -> Unit,
  itemText: @Composable (T) -> Unit,
  modifier: Modifier = Modifier,
) {
  var isExpanded by remember { mutableStateOf(false) }
  SettingListItem(
    headlineContent = headlineContent,
    supportingContent = { itemText(value) },
    trailingContent = {
      Box {
        Icon(Icons.Rounded.ArrowDropDown, contentDescription = null)
        OptionsMenu(
          isExpanded = isExpanded,
          onDismiss = { isExpanded = false },
          values = values,
          onValueChange = onValueChange,
          itemText = itemText,
        )
      }
    },
    modifier = modifier.clickable(role = Role.DropdownList) { isExpanded = true },
  )
}

@Composable
private fun <T> OptionsMenu(
  isExpanded: Boolean,
  onDismiss: () -> Unit,
  values: List<T>,
  onValueChange: (T) -> Unit,
  itemText: @Composable (T) -> Unit,
  itemIcon: (@Composable (T) -> Unit)? = null,
) {
  DropdownMenu(
    expanded = isExpanded,
    onDismissRequest = onDismiss,
  ) {
    for (option in values) {
      DropdownMenuItem(
        leadingIcon = itemIcon?.let { icon -> { icon(option) } },
        text = { itemText(option) },
        onClick = {
          onValueChange(option)
          onDismiss()
        },
      )
    }
  }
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
