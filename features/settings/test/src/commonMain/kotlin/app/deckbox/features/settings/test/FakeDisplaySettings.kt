package app.deckbox.features.settings.test

import app.deckbox.core.settings.CardGridStyle
import app.deckbox.core.settings.DeckCardConfig
import app.deckbox.core.settings.ExpansionCardStyle
import app.deckbox.core.settings.ImageExportConfig
import app.deckbox.core.settings.SortOption
import app.deckbox.features.settings.api.DisplaySettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** In-memory [DisplaySettings] with the same defaults as production. Writing a property emits on its flow. */
class FakeDisplaySettings : DisplaySettings {

  private val browseCardGridStyleFlow = MutableStateFlow(CardGridStyle.fromStorageKey(null))
  override var browseCardGridStyle: CardGridStyle by browseCardGridStyleFlow
  override fun observeBrowseCardGridStyle(): StateFlow<CardGridStyle> = browseCardGridStyleFlow

  private val expansionCardGridStyleFlow = MutableStateFlow(CardGridStyle.fromStorageKey(null))
  override var expansionCardGridStyle: CardGridStyle by expansionCardGridStyleFlow
  override fun observeExpansionCardGridStyle(): StateFlow<CardGridStyle> = expansionCardGridStyleFlow

  private val expansionCardStyleFlow = MutableStateFlow(ExpansionCardStyle.fromStorageKey(null))
  override var expansionCardStyle: ExpansionCardStyle by expansionCardStyleFlow
  override fun observeExpansionCardStyle(): StateFlow<ExpansionCardStyle> = expansionCardStyleFlow

  private val deckCardConfigFlow = MutableStateFlow(DeckCardConfig.DEFAULT)
  override var deckCardConfig: DeckCardConfig by deckCardConfigFlow
  override fun observeDeckCardConfig(): StateFlow<DeckCardConfig> = deckCardConfigFlow

  private val deckSortOrderFlow = MutableStateFlow(SortOption.fromStorageKey(null))
  override var deckSortOrder: SortOption by deckSortOrderFlow
  override fun observeDeckSortOrder(): StateFlow<SortOption> = deckSortOrderFlow

  private val boosterPackSortOrderFlow = MutableStateFlow(SortOption.fromStorageKey(null))
  override var boosterPackSortOrder: SortOption by boosterPackSortOrderFlow
  override fun observeBoosterPackSortOrder(): StateFlow<SortOption> = boosterPackSortOrderFlow

  private val imageExportConfigFlow = MutableStateFlow(ImageExportConfig.DEFAULT)
  override var imageExportConfig: ImageExportConfig by imageExportConfigFlow
  override fun observeImageExportConfig(): StateFlow<ImageExportConfig> = imageExportConfigFlow

  override fun reset() {
    browseCardGridStyle = CardGridStyle.fromStorageKey(null)
    expansionCardGridStyle = CardGridStyle.fromStorageKey(null)
    expansionCardStyle = ExpansionCardStyle.fromStorageKey(null)
    deckCardConfig = DeckCardConfig.DEFAULT
    deckSortOrder = SortOption.fromStorageKey(null)
    boosterPackSortOrder = SortOption.fromStorageKey(null)
    imageExportConfig = ImageExportConfig.DEFAULT
  }
}
