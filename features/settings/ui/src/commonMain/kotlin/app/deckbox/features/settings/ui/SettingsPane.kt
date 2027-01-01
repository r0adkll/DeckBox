package app.deckbox.features.settings.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.vector.ImageVector
import app.deckbox.features.settings.api.SettingsCapabilities
import app.deckbox.features.settings.api.screen.SettingsScreen
import deckbox.features.settings.ui.generated.resources.Res
import deckbox.features.settings.ui.generated.resources.settings_appearance_title
import deckbox.features.settings.ui.generated.resources.settings_games_title
import deckbox.features.settings.ui.generated.resources.settings_scrydex_title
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

  /** The app's panes. A new entry also needs its content in [SettingsUi]. */
  @Inject
  constructor() : this(
    entries = listOf(
      Entry(
        SettingsPane(
          page = SettingsScreen.Page.Games,
          title = Res.string.settings_games_title,
          icon = Icons.Rounded.Language,
        ),
      ),
      Entry(
        SettingsPane(
          page = SettingsScreen.Page.Appearance,
          title = Res.string.settings_appearance_title,
          icon = Icons.Rounded.Palette,
        ),
      ),
      Entry(
        SettingsPane(
          page = SettingsScreen.Page.Scrydex,
          title = Res.string.settings_scrydex_title,
          icon = Icons.Rounded.Key,
        ),
        isAvailable = { it.keyEntry },
      ),
      // GAP: the About pane, with the card attribution, goes here. The attribution's wording in design 0005,
      // Appendix E is a draft that the maintainer has not approved, so it is in no string yet.
    ),
  )

  fun availableIn(capabilities: SettingsCapabilities): List<SettingsPane> =
    entries.filter { it.isAvailable(capabilities) }.map { it.pane }

  internal class Entry(
    val pane: SettingsPane,
    val isAvailable: (SettingsCapabilities) -> Boolean = { true },
  )
}
