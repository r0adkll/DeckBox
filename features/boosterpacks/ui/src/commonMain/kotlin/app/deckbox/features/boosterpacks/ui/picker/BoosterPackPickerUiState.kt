package app.deckbox.features.boosterpacks.ui.picker

import androidx.compose.runtime.Immutable
import app.deckbox.core.coroutines.LoadState
import app.deckbox.core.decks.BoosterPack
import app.deckbox.features.boosterpacks.api.user.BoosterPackSummary
import com.slack.circuit.runtime.CircuitUiState
import kotlinx.collections.immutable.ImmutableList

@Immutable
data class BoosterPackPickerUiState(
  val packs: LoadState<out ImmutableList<BoosterPackSummary>>,
  val eventSink: (BoosterPackPickerUiEvent) -> Unit,
) : CircuitUiState

sealed interface BoosterPackPickerUiEvent {
  data object Close : BoosterPackPickerUiEvent
  data class BoosterPackClick(val boosterPack: BoosterPack) : BoosterPackPickerUiEvent
  data object NewPackClick : BoosterPackPickerUiEvent
}
