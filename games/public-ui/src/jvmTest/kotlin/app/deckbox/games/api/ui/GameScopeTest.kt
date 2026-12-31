package app.deckbox.games.api.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runComposeUiTest
import app.deckbox.core.cards.Card
import app.deckbox.core.cards.CardTextMode
import app.deckbox.core.games.Game
import app.deckbox.games.api.Label
import app.deckbox.games.api.ValidationIssue
import assertk.assertFailure
import assertk.assertThat
import assertk.assertions.isInstanceOf
import assertk.assertions.isSameInstanceAs
import kotlin.test.Test

@OptIn(ExperimentalTestApi::class)
class GameScopeTest {

  private val games = listOf(Game.Pokemon, Game.Lorcana).associateWith(::FakeGameUi)

  @Test
  fun `a scope provides its own game also inside another scope`() = runComposeUiTest {
    var outer: GameUi? = null
    var inner: GameUi? = null
    setContent {
      CompositionLocalProvider(LocalGameUis provides games) {
        GameScope(Game.Pokemon) {
          outer = LocalGameUi.current
          GameScope(Game.Lorcana) { inner = LocalGameUi.current }
        }
      }
    }

    assertThat(outer).isSameInstanceAs(games[Game.Pokemon])
    assertThat(inner).isSameInstanceAs(games[Game.Lorcana])
  }

  @Test
  fun `a game that is not in the build is refused`() {
    assertFailure {
      runComposeUiTest {
        setContent { CompositionLocalProvider(LocalGameUis provides games) { GameScope(Game.Gundam) {} } }
      }
    }.isInstanceOf<IllegalStateException>()
  }

  @Test
  fun `there is no game outside a scope`() {
    assertFailure {
      runComposeUiTest { setContent { LocalGameUi.current } }
    }.isInstanceOf<IllegalStateException>()
  }
}

private class FakeGameUi(override val game: Game) : GameUi {
  override val identity: GameIdentity get() = error("Not used")

  @Composable
  override fun Symbol(token: String, modifier: Modifier) = Unit

  override fun knows(token: String): Boolean = false

  @Composable
  override fun Attributes(card: Card, textMode: CardTextMode, modifier: Modifier) = Unit

  @Composable
  override fun label(label: Label): String = label.key

  @Composable
  override fun tip(label: Label): TipText = TipText(label.key, emptyList(), action = null)

  @Composable
  override fun message(issue: ValidationIssue.GameSpecific): String = issue.code
}
