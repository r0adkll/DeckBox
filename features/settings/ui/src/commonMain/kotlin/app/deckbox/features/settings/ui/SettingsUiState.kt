package app.deckbox.features.settings.ui

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import app.deckbox.core.app.ApplicationInfo
import app.deckbox.core.cards.CardTextMode
import app.deckbox.core.games.Game
import app.deckbox.features.settings.api.ThemeMode
import app.deckbox.features.settings.api.screen.SettingsScreen
import com.slack.circuit.runtime.CircuitUiEvent
import com.slack.circuit.runtime.CircuitUiState

@Stable
data class SettingsUiState(
  /** In the order they are listed. A two-pane layout selects the first one by default. */
  val panes: List<SettingsPane>,
  val applicationInfo: ApplicationInfo,
  val games: GamesSettingsInfo,
  val appearance: AppearanceSettingsInfo,
  val eventSink: (SettingsUiEvent) -> Unit,
) : CircuitUiState

@Immutable
data class GamesSettingsInfo(
  /** The games of this build, in the order they are listed. */
  val games: List<GameLanguages>,
  /** Null while every game has English alone, which hides the row. */
  val cardTextMode: CardTextMode?,
)

/** @property languages those [game] offers, English first */
@Immutable
data class GameLanguages(
  val game: Game,
  val languages: List<LanguageOption>,
)

/** @property locked whether it cannot be switched off */
@Immutable
data class LanguageOption(
  val code: String,
  val enabled: Boolean,
  val locked: Boolean,
)

@Immutable
data class AppearanceSettingsInfo(
  val themeMode: ThemeMode,
  /** Null where the build does not support it, which hides the row. */
  val useDynamicColors: Boolean?,
)

sealed interface SettingsUiEvent : CircuitUiEvent {

  /** Goes back one page. */
  data object Back : SettingsUiEvent

  /** Leaves settings, however many of its pages are on the back stack. */
  data object Close : SettingsUiEvent

  /** Opens a pane on its own. A two-pane layout selects it instead, without an event. */
  data class PaneClick(val pane: SettingsPane) : SettingsUiEvent

  /** [page] is now the one on screen, in either layout. The list alone is [SettingsScreen.Page.Root]. */
  data class PageShown(val page: SettingsScreen.Page) : SettingsUiEvent

  sealed interface GamesEvent : SettingsUiEvent {
    data class LanguageEnabled(val game: Game, val language: String, val enabled: Boolean) : GamesEvent
    data class CardText(val mode: CardTextMode) : GamesEvent
  }

  sealed interface AppearanceEvent : SettingsUiEvent {
    data class Theme(val mode: ThemeMode) : AppearanceEvent
    data class DynamicColors(val enabled: Boolean) : AppearanceEvent
  }
}
