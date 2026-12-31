package app.deckbox.features.settings.ui

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.vector.ImageVector
import app.deckbox.features.settings.api.SettingsCapabilities
import app.deckbox.features.settings.api.screen.SettingsScreen
import dev.zacsweers.metro.Inject
import org.jetbrains.compose.resources.StringResource

/** A row in the settings list, which opens [page]. */
@Immutable
data class SettingsPane(
  val page: SettingsScreen.Page,
  val title: StringResource,
  val icon: ImageVector,
)

/** The panes of the settings list, in order, each with the builds that have it. */
class SettingsPanes internal constructor(private val entries: List<Entry>) {

  /**
   * The app's panes. There are none yet: Games and languages (#486) is the first. A new entry also needs its content in
   * [SettingsUi].
   */
  @Inject
  constructor() : this(entries = emptyList())

  fun availableIn(capabilities: SettingsCapabilities): List<SettingsPane> =
    entries.filter { it.isAvailable(capabilities) }.map { it.pane }

  internal class Entry(
    val pane: SettingsPane,
    val isAvailable: (SettingsCapabilities) -> Boolean = { true },
  )
}
