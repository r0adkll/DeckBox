package app.deckbox.ui.settings

import androidx.compose.runtime.Composable
import app.deckbox.common.screens.SettingsScreen
import app.deckbox.common.settings.DeckBoxSettings
import app.deckbox.core.di.UiScope
import com.slack.circuit.codegen.annotations.CircuitInject
import com.slack.circuit.runtime.Navigator
import com.slack.circuit.runtime.presenter.Presenter
import dev.zacsweers.metro.Inject

@CircuitInject(SettingsScreen::class, UiScope::class)
@Inject
class SettingsPresenter(
  private val navigator: Navigator,
  private val deckBoxSettings: DeckBoxSettings,
) : Presenter<SettingsUiState> {

  @Composable
  override fun present(): SettingsUiState {
    return SettingsUiState(
      options = "",
    ) { event ->
      when (event) {
        SettingsUiEvent.NavigateBack -> navigator.pop()
      }
    }
  }
}
