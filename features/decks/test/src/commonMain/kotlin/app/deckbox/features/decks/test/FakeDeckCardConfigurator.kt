package app.deckbox.features.decks.test

import app.deckbox.core.settings.DeckCardConfig
import app.deckbox.features.decks.api.DeckCardConfigurator
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

class FakeDeckCardConfigurator : DeckCardConfigurator {

  val config = MutableStateFlow(DeckCardConfig.DEFAULT)

  override fun observeConfig(): Flow<DeckCardConfig> = config

  override fun update(config: DeckCardConfig) {
    this.config.value = config
  }
}
