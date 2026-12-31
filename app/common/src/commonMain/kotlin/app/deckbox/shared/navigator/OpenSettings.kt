package app.deckbox.shared.navigator

import app.deckbox.features.settings.api.screen.SettingsScreen
import com.slack.circuit.runtime.Navigator

/** Opens settings above the current screen, so that Back returns to it. Does nothing if settings is already open. */
fun Navigator.openSettings() {
  if (peek() !is SettingsScreen) goTo(SettingsScreen())
}
