package app.deckbox.shared.navigator

import app.deckbox.common.screens.DeckBoxScreen
import app.deckbox.common.screens.RootScreen
import com.slack.circuit.runtime.Navigator
import com.slack.circuit.runtime.navigation.NavStackList
import com.slack.circuit.runtime.screen.PopResult
import com.slack.circuit.runtime.screen.Screen

/**
 * A custom navigator for automatically navigating certain marked [DeckBoxScreen]s
 * to the detail panel if side-detail navigation is enabled
 */
class MainDetailNavigator(
  private val mainNavigator: Navigator,
  private val detailNavigator: Navigator,
  private val isDetailEnabled: Boolean,
) : Navigator {
  override fun goTo(screen: Screen): Boolean {
    return when (screen) {
      is DeckBoxScreen -> {
        if (isDetailEnabled && screen.presentation.isDetailScreen) {
          detailNavigator.resetRoot(screen)
          true
        } else {
          mainNavigator.goTo(screen)
        }
      }

      else -> mainNavigator.goTo(screen)
    }
  }

  override fun forward(): Boolean {
    return mainNavigator.forward()
  }

  override fun backward(): Boolean {
    return mainNavigator.backward()
  }

  override fun pop(result: PopResult?): Screen? {
    return mainNavigator.pop(result)
  }

  override fun resetRoot(newRoot: Screen, options: Navigator.StateOptions): List<Screen> {
    // We should reset to root for the detail navigator too so that any side content
    // gets reset when the main nav context changes
    detailNavigator.resetRoot(RootScreen())
    return mainNavigator.resetRoot(newRoot, options)
  }

  override fun peek(): Screen? {
    return mainNavigator.peek()
  }

  override fun peekBackStack(): List<Screen> {
    return mainNavigator.peekBackStack()
  }

  override fun peekNavStack(): NavStackList<Screen>? {
    return mainNavigator.peekNavStack()
  }
}
