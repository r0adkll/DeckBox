package app.deckbox.features.boosterpacks.ui.picker

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import app.deckbox.common.compose.overlays.overlayResult
import app.deckbox.common.screens.BoosterPackPickerScreen
import app.deckbox.common.screens.BoosterPackPickerScreen.Response
import app.deckbox.core.di.UiScope
import app.deckbox.features.boosterpacks.api.BoosterPackRepository
import app.deckbox.features.boosterpacks.ui.list.BoosterPackLoadState
import com.slack.circuit.codegen.annotations.CircuitInject
import com.slack.circuit.runtime.Navigator
import com.slack.circuit.runtime.presenter.Presenter
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

@CircuitInject(BoosterPackPickerScreen::class, UiScope::class)
@Inject
class BoosterPackPickerPresenter(
  private val navigator: Navigator,
  private val screen: BoosterPackPickerScreen,
  private val repository: BoosterPackRepository,
) : Presenter<BoosterPackPickerUiState> {

  @Composable
  override fun present(): BoosterPackPickerUiState {
    val packLoadState by remember(screen) {
      repository.observeBoosterPacks()
        .map { BoosterPackLoadState.Loaded(it) }
        .catch {
          @Suppress("UNUSED_EXPRESSION")
          BoosterPackLoadState.Error
        }
    }.collectAsState(BoosterPackLoadState.Loading)

    return BoosterPackPickerUiState(
      packLoadState = packLoadState,
    ) { event ->
      when (event) {
        BoosterPackPickerUiEvent.Close -> navigator.pop()
        BoosterPackPickerUiEvent.NewPackClick -> navigator.overlayResult(Response.NewPack)
        is BoosterPackPickerUiEvent.BoosterPackClick -> navigator.overlayResult(
          Response.Pack(event.boosterPack.id, event.boosterPack.name),
        )
      }
    }
  }
}
