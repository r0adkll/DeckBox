package app.deckbox.decks.impl

import app.deckbox.core.di.UserScope
import app.deckbox.core.settings.DeckCardConfig
import app.deckbox.features.decks.api.DeckCardConfigurator
import app.deckbox.features.settings.api.DisplaySettings
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.flow.Flow

@Inject
@ContributesBinding(UserScope::class)
class SettingsDeckCardConfigurator(
  private val settings: DisplaySettings,
) : DeckCardConfigurator {

  override fun observeConfig(): Flow<DeckCardConfig> {
    return settings.observeDeckCardConfig()
  }

  override fun update(config: DeckCardConfig) {
    settings.deckCardConfig = config
  }
}
