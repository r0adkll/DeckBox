package app.deckbox.decks.impl

import app.deckbox.common.settings.DeckBoxSettings
import app.deckbox.core.di.UserScope
import app.deckbox.core.settings.DeckCardConfig
import app.deckbox.features.decks.api.DeckCardConfigurator
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.flow.Flow

@Inject
@ContributesBinding(UserScope::class)
class SettingsDeckCardConfigurator(
  private val settings: DeckBoxSettings,
) : DeckCardConfigurator {

  override fun observeConfig(): Flow<DeckCardConfig> {
    return settings.observeDeckCardConfig()
  }

  override fun update(config: DeckCardConfig) {
    settings.deckCardConfig = config
  }
}
