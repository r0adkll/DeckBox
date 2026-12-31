package app.deckbox.shared.navigator

import app.deckbox.common.screens.UrlScreen
import com.slack.circuit.runtime.Navigator
import com.slack.circuit.runtime.navigation.NavStackList
import com.slack.circuit.runtime.screen.PopResult
import com.slack.circuit.runtime.screen.Screen

class OpenUrlNavigator(
  private val navigator: Navigator,
  private val onOpenUrl: (String) -> Unit,
) : Navigator {
  override fun goTo(screen: Screen): Boolean {
    return when (screen) {
      is UrlScreen -> {
        onOpenUrl(screen.url)
        true
      }
      else -> navigator.goTo(screen)
    }
  }

  override fun forward(): Boolean {
    return navigator.forward()
  }

  override fun backward(): Boolean {
    return navigator.backward()
  }

  override fun pop(result: PopResult?): Screen? {
    return navigator.pop(result)
  }

  override fun resetRoot(newRoot: Screen, options: Navigator.StateOptions): List<Screen> {
    return navigator.resetRoot(newRoot, options)
  }

  override fun peek(): Screen? {
    return navigator.peek()
  }

  override fun peekBackStack(): List<Screen> {
    return navigator.peekBackStack()
  }

  override fun peekNavStack(): NavStackList<Screen>? {
    return navigator.peekNavStack()
  }
}
