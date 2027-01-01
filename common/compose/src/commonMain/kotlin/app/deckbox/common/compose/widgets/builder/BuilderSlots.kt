package app.deckbox.common.compose.widgets.builder

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import app.deckbox.games.api.Label

/**
 * What the builder widgets ask of a game, since this module knows none. Design 0006, section 3.
 *
 * A screen gets its game's from `rememberBuilderSlots` in `:games:public-ui`.
 *
 * @property symbol draws a symbol token
 * @property label the text of any label except a tip's
 * @property tip the text of the label of a [DeckTip][app.deckbox.games.api.DeckTip]
 */
@Immutable
class BuilderSlots(
  val symbol: @Composable (token: String, modifier: Modifier) -> Unit,
  val label: @Composable (Label) -> String,
  val tip: @Composable (Label) -> BuilderTipText,
)

/**
 * @property lines pieces of advice, each drawn on its own
 * @property action text of the button; null for a tip that opens no picker
 */
@Immutable
data class BuilderTipText(
  val title: String,
  val lines: List<String>,
  val action: String?,
)
