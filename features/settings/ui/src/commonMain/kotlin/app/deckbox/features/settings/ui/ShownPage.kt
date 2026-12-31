package app.deckbox.features.settings.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.setValue
import app.deckbox.features.settings.api.screen.SettingsScreen
import kotlinx.coroutines.flow.Flow

/** The page on screen. One presenter serves every pane, so state that costs I/O is collected through this. */
@Stable
internal class ShownPage(initial: SettingsScreen.Page) {

  var page by mutableStateOf(initial)

  /** Collects [flow] only while [page] is shown, and keeps the last value otherwise. */
  @Composable
  fun <T> collectWhileShown(page: SettingsScreen.Page, initial: T, flow: () -> Flow<T>): State<T> {
    val isShown = this.page == page
    return produceState(initial, isShown) {
      if (isShown) flow().collect { value = it }
    }
  }
}
