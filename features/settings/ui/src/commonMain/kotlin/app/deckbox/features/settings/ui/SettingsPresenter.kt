package app.deckbox.features.settings.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import app.deckbox.core.app.ApplicationInfo
import app.deckbox.core.di.UiScope
import app.deckbox.features.settings.api.SettingsCapabilities
import app.deckbox.features.settings.api.screen.SettingsScreen
import com.slack.circuit.codegen.annotations.CircuitInject
import com.slack.circuit.runtime.Navigator
import com.slack.circuit.runtime.popUntil
import com.slack.circuit.runtime.presenter.Presenter
import dev.zacsweers.metro.Inject

@CircuitInject(SettingsScreen::class, UiScope::class)
@Inject
class SettingsPresenter(
  private val screen: SettingsScreen,
  private val navigator: Navigator,
  private val capabilities: SettingsCapabilities,
  private val applicationInfo: ApplicationInfo,
  private val settingsPanes: SettingsPanes,
) : Presenter<SettingsUiState> {

  @Composable
  override fun present(): SettingsUiState {
    val panes = remember { settingsPanes.availableIn(capabilities) }
    val shownPage = remember { ShownPage(screen.page) }

    return SettingsUiState(
      panes = panes,
      applicationInfo = applicationInfo,
    ) { event ->
      when (event) {
        SettingsUiEvent.Back -> navigator.pop()
        SettingsUiEvent.Close -> navigator.popUntil { it !is SettingsScreen }
        is SettingsUiEvent.PaneClick -> navigator.goTo(SettingsScreen(event.pane.page))
        is SettingsUiEvent.PageShown -> shownPage.page = event.page
      }
    }
  }
}
