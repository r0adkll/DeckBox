package app.deckbox.features.settings.ui.panes

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.deckbox.features.settings.ui.AppearanceSettingsInfo
import app.deckbox.features.settings.ui.SettingsUiEvent.AppearanceEvent
import app.deckbox.features.settings.ui.composables.SettingPaneLayout
import app.deckbox.features.settings.ui.composables.SwitchSetting
import app.deckbox.features.settings.ui.composables.ThemeModeSetting
import deckbox.features.settings.ui.generated.resources.Res
import deckbox.features.settings.ui.generated.resources.setting_dynamic_color_description
import deckbox.features.settings.ui.generated.resources.setting_dynamic_color_title
import deckbox.features.settings.ui.generated.resources.settings_appearance_title
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun AppearancePane(
  info: AppearanceSettingsInfo,
  onEvent: (AppearanceEvent) -> Unit,
  onBackClick: (() -> Unit)?,
  modifier: Modifier = Modifier,
) {
  SettingPaneLayout(
    title = stringResource(Res.string.settings_appearance_title),
    onBackClick = onBackClick,
    modifier = modifier,
  ) {
    ThemeModeSetting(
      themeMode = info.themeMode,
      onThemeModeChange = { onEvent(AppearanceEvent.Theme(it)) },
    )
    if (info.useDynamicColors != null) {
      SwitchSetting(
        value = info.useDynamicColors,
        onValueChange = { onEvent(AppearanceEvent.DynamicColors(it)) },
        headlineContent = { Text(stringResource(Res.string.setting_dynamic_color_title)) },
        supportingContent = { Text(stringResource(Res.string.setting_dynamic_color_description)) },
      )
    }
  }
}
