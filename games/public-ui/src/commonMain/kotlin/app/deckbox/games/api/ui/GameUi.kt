package app.deckbox.games.api.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.ui.Modifier
import app.deckbox.core.cards.Card
import app.deckbox.core.cards.CardTextMode
import app.deckbox.core.games.Game
import app.deckbox.games.api.Label
import app.deckbox.games.api.ValidationIssue
import org.jetbrains.compose.resources.StringResource

/**
 * The few things a game draws and words for shared screens. Design 0006, section 3.
 *
 * **Provisional.** It has what Pokémon needs, and changes when a second game's review shows what another one needs.
 *
 * Each game contributes one into a `Map<Game, GameUi>` in `AppScope`, under its
 * [GameKey][app.deckbox.games.api.GameKey]. A screen reads its game's from [LocalGameUi].
 */
@Stable
interface GameUi {
  val game: Game
  val identity: GameIdentity

  /**
   * Draws [token], with its name as the content description. A token this game does not know is drawn as a
   * [GenericSymbol][app.deckbox.common.compose.widgets.GenericSymbol].
   */
  @Composable
  fun Symbol(token: String, modifier: Modifier)

  /** Whether the game has a drawing for [token]. */
  fun knows(token: String): Boolean

  /**
   * The part of card detail that only this game has.
   *
   * @param textMode which text a card that is not in English shows. Text with no translation is shown as printed
   */
  @Composable
  fun Attributes(card: Card, textMode: CardTextMode, modifier: Modifier)

  /**
   * The text of any label except a tip's.
   *
   * @throws IllegalArgumentException if this game has no such label
   */
  @Composable
  fun label(label: Label): String

  /**
   * The text of the label of a [DeckTip][app.deckbox.games.api.DeckTip].
   *
   * @throws IllegalArgumentException if this game has no such tip
   */
  @Composable
  fun tip(label: Label): TipText

  /** @throws IllegalArgumentException if this game's rules do not report such an issue */
  @Composable
  fun message(issue: ValidationIssue.GameSpecific): String
}

/**
 * How a game is presented where it is named. Design 0006, Appendix A, which also has a glyph, an accent and a notice.
 * They come with the work that uses them.
 */
@Immutable
data class GameIdentity(
  val name: StringResource,
)

/**
 * The text of a tip. Design 0006, section 3.
 *
 * @property lines pieces of advice, each drawn on its own
 * @property action text of the button; null for a tip that opens no picker
 */
@Immutable
data class TipText(
  val title: String,
  val lines: List<String>,
  val action: String?,
)
