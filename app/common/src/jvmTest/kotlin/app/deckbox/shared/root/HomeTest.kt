package app.deckbox.shared.root

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.material3.Text
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.WindowSizeClass
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import app.deckbox.common.compose.LocalWindowSizeClass
import app.deckbox.common.screens.BrowseScreen
import app.deckbox.core.games.Game
import app.deckbox.expansions.screen.ExpansionsScreen
import app.deckbox.features.boosterpacks.api.screen.BoosterPackScreen
import app.deckbox.features.decks.api.screen.DecksScreen
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEqualTo
import com.slack.circuit.backstack.SaveableBackStack
import com.slack.circuit.foundation.Circuit
import com.slack.circuit.foundation.CircuitCompositionLocals
import com.slack.circuit.foundation.rememberCircuitNavigator
import com.slack.circuit.runtime.screen.Screen
import kotlin.test.Test

@OptIn(ExperimentalTestApi::class)
class HomeTest {

  private val phone = DpSize(400.dp, 800.dp)
  private val desktop = DpSize(1000.dp, 800.dp)

  @Test
  fun theTabsOpenTheScreensOfTheRootKeysGame() {
    listOf(phone, desktop).forEach { size ->
      listOf(Game.Pokemon, Game.Lorcana).forEach { game ->
        runComposeUiTest {
          val backStack = SaveableBackStack(DecksScreen(game))
          setHome(backStack, size)

          listOf(
            "Packs" to BoosterPackScreen(game),
            "Expansions" to ExpansionsScreen(game),
            "Browse" to BrowseScreen(game),
            "Decks" to DecksScreen(game),
          ).forEach { (tab, screen) ->
            onTab(tab).performClick()
            waitForIdle()
            assertThat(backStack.map { it.screen }).containsExactly(screen)
            onTab(tab).assertIsSelected()
          }
        }
      }
    }
  }

  @Test
  fun theTabsFollowTheRootWhenItsGameChanges() = runComposeUiTest {
    val backStack = SaveableBackStack(DecksScreen(Game.Pokemon))
    setHome(backStack, phone)

    runOnIdle {
      backStack.push(ExpansionsScreen(Game.Lorcana))
      val lorcana = checkNotNull(backStack.pop())
      backStack.pop()
      backStack.push(lorcana)
    }
    onTab("Expansions").assertIsSelected()
    onTab("Browse").performClick()
    waitForIdle()

    assertThat(backStack.map { it.screen }).containsExactly(BrowseScreen(Game.Lorcana))
  }

  @Test
  fun theTabsAreThoseOfTheRootAndNotOfTheScreenAboveIt() = runComposeUiTest {
    val backStack = SaveableBackStack(DecksScreen(Game.Lorcana)).apply { push(BrowseScreen(Game.Pokemon)) }
    setHome(backStack, phone)

    onTab("Decks").assertIsSelected()
    onTab("Browse").assertIsNotSelected().performClick()
    waitForIdle()

    assertThat(backStack.topRecord?.screen).isEqualTo(BrowseScreen(Game.Lorcana))
  }

  /** A tab, not the screen's own text: the screens here show their key. */
  private fun ComposeUiTest.onTab(name: String) = onNode(isSelectable() and hasText(name))

  @OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
  private fun ComposeUiTest.setHome(backStack: SaveableBackStack, size: DpSize) {
    val circuit = Circuit.Builder()
      .setOnUnavailableContent { screen: Screen, modifier -> Text(screen.toString(), modifier) }
      .build()
    setContent {
      CompositionLocalProvider(LocalWindowSizeClass provides WindowSizeClass.calculateFromSize(size)) {
        CircuitCompositionLocals(circuit) {
          Home(
            backstack = backStack,
            navigator = rememberCircuitNavigator(backStack, onRootPop = {}),
            windowInsets = WindowInsets(),
          )
        }
      }
    }
  }
}
