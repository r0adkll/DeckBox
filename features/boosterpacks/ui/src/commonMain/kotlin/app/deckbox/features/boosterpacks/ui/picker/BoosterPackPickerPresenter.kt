package app.deckbox.features.boosterpacks.ui.picker

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import app.deckbox.common.compose.overlays.overlayResult
import app.deckbox.common.screens.BoosterPackPickerScreen
import app.deckbox.common.screens.BoosterPackPickerScreen.Response
import app.deckbox.core.coroutines.LoadState
import app.deckbox.core.di.UiScope
import app.deckbox.features.boosterpacks.api.user.UserBoosterPackRepository
import app.deckbox.features.boosterpacks.ui.list.observeBoosterPacks
import com.slack.circuit.codegen.annotations.CircuitInject
import com.slack.circuit.runtime.Navigator
import com.slack.circuit.runtime.presenter.Presenter
import dev.zacsweers.metro.Inject

@CircuitInject(BoosterPackPickerScreen::class, UiScope::class)
@Inject
class BoosterPackPickerPresenter(
  private val navigator: Navigator,
  private val screen: BoosterPackPickerScreen,
  private val repository: UserBoosterPackRepository,
) : Presenter<BoosterPackPickerUiState> {

  @Composable
  override fun present(): BoosterPackPickerUiState {
    var attempt by remember { mutableIntStateOf(0) }
    val packs = key(attempt) {
      remember { repository.observeBoosterPacks(screen.game) }.collectAsState(LoadState.Loading).value
    }

    return BoosterPackPickerUiState(packs) { event ->
      when (event) {
        BoosterPackPickerUiEvent.Close -> navigator.pop()
        BoosterPackPickerUiEvent.Retry -> attempt++
        BoosterPackPickerUiEvent.NewPackClick -> navigator.overlayResult(Response.NewPack)
        is BoosterPackPickerUiEvent.BoosterPackClick -> navigator.overlayResult(
          Response.Pack(event.boosterPack.id, event.boosterPack.name),
        )
      }
    }
  }
}
