package app.deckbox.features.settings.ui.composables

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp

/** A row in the settings list. [selected] is null where choosing a row opens its pane instead of selecting it. */
@Suppress("DEPRECATION") // ListItem: its replacement lays items out differently
@Composable
internal fun SettingPaneListItem(
  icon: @Composable () -> Unit,
  title: @Composable () -> Unit,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  subtitle: (@Composable () -> Unit)? = null,
  selected: Boolean? = null,
) {
  val isSelected = selected == true
  ListItem(
    modifier = modifier
      .clip(MaterialTheme.shapes.large)
      .then(
        if (selected != null) {
          Modifier.selectable(selected = selected, onClick = onClick)
        } else {
          Modifier.clickable(onClick = onClick)
        },
      ),
    headlineContent = {
      ProvideTextStyle(MaterialTheme.typography.titleMedium, title)
    },
    supportingContent = subtitle,
    leadingContent = {
      Box(
        modifier = Modifier
          .background(MaterialTheme.colorScheme.primaryContainer, CircleShape)
          .size(40.dp),
        contentAlignment = Alignment.Center,
      ) {
        CompositionLocalProvider(
          LocalContentColor provides MaterialTheme.colorScheme.onPrimaryContainer,
          content = icon,
        )
      }
    },
    colors = if (isSelected) {
      ListItemDefaults.colors(
        containerColor = MaterialTheme.colorScheme.secondaryContainer,
        headlineColor = MaterialTheme.colorScheme.onSecondaryContainer,
        supportingColor = MaterialTheme.colorScheme.onSecondaryContainer,
      )
    } else {
      ListItemDefaults.colors()
    },
  )
}
