package app.deckbox.features.settings.ui.panes

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.deckbox.core.cards.CardTextMode
import app.deckbox.core.games.Game
import app.deckbox.features.settings.api.GameSettings.Companion.ENGLISH
import app.deckbox.features.settings.api.GameSettings.Companion.JAPANESE
import app.deckbox.features.settings.ui.GamesSettingsInfo
import app.deckbox.features.settings.ui.LanguageOption
import app.deckbox.features.settings.ui.SettingsUiEvent.GamesEvent
import app.deckbox.features.settings.ui.composables.Header
import app.deckbox.features.settings.ui.composables.InfoNotice
import app.deckbox.features.settings.ui.composables.LongDropdownSetting
import app.deckbox.features.settings.ui.composables.SettingListItem
import app.deckbox.features.settings.ui.composables.SettingPaneLayout
import app.deckbox.features.settings.ui.composables.SwitchSetting
import app.deckbox.games.api.ui.LocalGameUis
import deckbox.features.settings.ui.generated.resources.Res
import deckbox.features.settings.ui.generated.resources.language_english
import deckbox.features.settings.ui.generated.resources.language_japanese
import deckbox.features.settings.ui.generated.resources.setting_card_text_english
import deckbox.features.settings.ui.generated.resources.setting_card_text_printed
import deckbox.features.settings.ui.generated.resources.setting_card_text_title
import deckbox.features.settings.ui.generated.resources.setting_english_cards_description
import deckbox.features.settings.ui.generated.resources.setting_english_cards_title
import deckbox.features.settings.ui.generated.resources.setting_games_notice
import deckbox.features.settings.ui.generated.resources.setting_japanese_cards_description
import deckbox.features.settings.ui.generated.resources.setting_japanese_cards_title
import deckbox.features.settings.ui.generated.resources.settings_games_title
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun GamesPane(
  info: GamesSettingsInfo,
  onEvent: (GamesEvent) -> Unit,
  onBackClick: (() -> Unit)?,
  modifier: Modifier = Modifier,
) {
  SettingPaneLayout(
    title = stringResource(Res.string.settings_games_title),
    onBackClick = onBackClick,
    modifier = modifier,
  ) {
    for ((game, languages) in info.games) {
      Header(gameName(game))
      for (language in languages) {
        LanguageSetting(
          language = language,
          onEnabledChange = { onEvent(GamesEvent.LanguageEnabled(game, language.code, it)) },
        )
      }
    }
    if (info.cardTextMode != null) {
      CardTextSetting(
        mode = info.cardTextMode,
        onModeChange = { onEvent(GamesEvent.CardText(it)) },
      )
    }
    InfoNotice(stringResource(Res.string.setting_games_notice))
  }
}

@Composable
private fun LanguageSetting(language: LanguageOption, onEnabledChange: (Boolean) -> Unit) {
  val text = languageText(language.code)
  val title = @Composable { Text(stringResource(text.title)) }
  val description = @Composable { Text(stringResource(text.description)) }
  if (language.locked) {
    SettingListItem(headlineContent = title, supportingContent = description)
  } else {
    SwitchSetting(
      value = language.enabled,
      onValueChange = onEnabledChange,
      headlineContent = title,
      supportingContent = description,
    )
  }
}

@Composable
private fun CardTextSetting(mode: CardTextMode, onModeChange: (CardTextMode) -> Unit) {
  LongDropdownSetting(
    value = mode,
    values = CardTextMode.entries,
    onValueChange = onModeChange,
    headlineContent = { Text(stringResource(Res.string.setting_card_text_title)) },
    itemText = {
      Text(
        stringResource(
          when (it) {
            CardTextMode.English -> Res.string.setting_card_text_english
            CardTextMode.Printed -> Res.string.setting_card_text_printed
          },
        ),
      )
    },
  )
}

@Composable
internal fun gameName(game: Game): String {
  val gameUi = LocalGameUis.current[game] ?: error("LocalGameUis has no GameUi for $game")
  return stringResource(gameUi.identity.name)
}

@Composable
internal fun languageName(code: String): String = stringResource(languageText(code).name)

private class LanguageText(val name: StringResource, val title: StringResource, val description: StringResource)

/** A game that offers another language needs its wording here. */
private fun languageText(code: String): LanguageText = when (code) {
  ENGLISH -> LanguageText(
    name = Res.string.language_english,
    title = Res.string.setting_english_cards_title,
    description = Res.string.setting_english_cards_description,
  )
  JAPANESE -> LanguageText(
    name = Res.string.language_japanese,
    title = Res.string.setting_japanese_cards_title,
    description = Res.string.setting_japanese_cards_description,
  )
  else -> error("Settings has no wording for the language $code")
}
