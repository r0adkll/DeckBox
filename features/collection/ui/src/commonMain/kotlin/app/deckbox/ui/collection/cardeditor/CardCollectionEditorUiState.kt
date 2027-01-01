package app.deckbox.ui.collection.cardeditor

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import app.deckbox.core.cards.Card
import app.deckbox.core.coroutines.LoadState
import com.slack.circuit.runtime.CircuitUiEvent
import com.slack.circuit.runtime.CircuitUiState

@Stable
data class CardCollectionEditorUiState(
  /** Null until it is loaded, and when that fails. */
  val card: Card?,
  /** The card's own variants in its order, then those the user owns that the card no longer has. */
  val variants: LoadState<out List<VariantCount>>,
  /** The copies of every variant. */
  val totalCount: Int,
  val eventSink: (CardCollectionEditorUiEvent) -> Unit,
) : CircuitUiState

/**
 * How many copies of a variant the user owns.
 *
 * @property name the upstream variant name, such as `reverseHolofoil`
 * @property count every copy, whatever its condition or grade
 * @property plainCount the copies with no condition and no grade, which are the only ones the editor removes
 * @property isOffered whether copies can be added. False for a variant that the card no longer has
 */
@Immutable
data class VariantCount(
  val name: String,
  val count: Int,
  val plainCount: Int,
  val isOffered: Boolean,
)

sealed interface CardCollectionEditorUiEvent : CircuitUiEvent {
  data object Close : CardCollectionEditorUiEvent

  /** Loads the card and its counts again after that failed. */
  data object Retry : CardCollectionEditorUiEvent
  data class Increment(val variant: String) : CardCollectionEditorUiEvent
  data class Decrement(val variant: String) : CardCollectionEditorUiEvent
}
