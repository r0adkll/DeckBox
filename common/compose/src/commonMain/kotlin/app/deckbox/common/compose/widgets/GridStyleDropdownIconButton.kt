package app.deckbox.common.compose.widgets

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Grid3x3
import androidx.compose.material.icons.rounded.Grid4x4
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.ViewCompact
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.deckbox.core.settings.CardGridStyle
import deckbox.common.compose.generated.resources.Res
import deckbox.common.compose.generated.resources.grid_style_compact
import deckbox.common.compose.generated.resources.grid_style_large
import deckbox.common.compose.generated.resources.grid_style_small
import org.jetbrains.compose.resources.stringResource

@Composable
fun GridStyleDropdownIconButton(
  selected: CardGridStyle?,
  onOptionClick: (CardGridStyle) -> Unit,
  modifier: Modifier = Modifier,
) {
  DropdownIconButton(
    selected = selected,
    options = CardGridStyle.All,
    onOptionClick = onOptionClick,
    icon = { Icon(Icons.Rounded.GridView, contentDescription = null) },
    optionText = { option ->
      Text(
        text = when (option) {
          CardGridStyle.Large -> stringResource(Res.string.grid_style_large)
          CardGridStyle.Small -> stringResource(Res.string.grid_style_small)
          CardGridStyle.Compact -> stringResource(Res.string.grid_style_compact)
        },
      )
    },
    optionIcon = { option ->
      Icon(
        when (option) {
          CardGridStyle.Large -> Icons.Rounded.Grid3x3
          CardGridStyle.Small -> Icons.Rounded.Grid4x4
          CardGridStyle.Compact -> Icons.Rounded.ViewCompact
        },
        contentDescription = null,
      )
    },
    modifier = modifier,
  )
}
