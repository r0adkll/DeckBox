package app.deckbox.features.boosterpacks.ui.list

import androidx.compose.runtime.Stable
import app.deckbox.core.coroutines.LoadState
import app.deckbox.core.games.Game
import app.deckbox.core.settings.SortOption
import app.deckbox.features.boosterpacks.api.user.BoosterPackSummary
import app.deckbox.features.decks.api.screen.DeckPickerScreen
import com.slack.circuit.runtime.CircuitUiState
import kotlinx.collections.immutable.ImmutableList

/** @property sortOption one of [BoosterPackSortOptions] */
@Stable
data class BoosterPackUiState(
  val game: Game,
  val packs: LoadState<out ImmutableList<BoosterPackSummary>>,
  val sortOption: SortOption,
  val eventSink: (BoosterPackUiEvent) -> Unit,
) : CircuitUiState

sealed interface BoosterPackUiEvent {
  /** Loads the packs again after they failed. */
  data object Retry : BoosterPackUiEvent
  data object CreateNew : BoosterPackUiEvent
  data object OpenAppSettings : BoosterPackUiEvent

  data class BoosterPackClick(val packId: String) : BoosterPackUiEvent
  data class Delete(val packId: String) : BoosterPackUiEvent
  data class Duplicate(val packId: String) : BoosterPackUiEvent

  /** Opens a new deck with the cards of the pack. */
  data class NewDeck(val packId: String) : BoosterPackUiEvent
  data class AddToDeck(
    val deck: DeckPickerScreen.Response.Deck,
    val packId: String,
  ) : BoosterPackUiEvent
  data class ChangeSortOption(val sortOption: SortOption) : BoosterPackUiEvent
}
