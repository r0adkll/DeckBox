package app.deckbox.features.settings.api

import app.deckbox.core.settings.CardGridStyle
import app.deckbox.core.settings.DeckCardConfig
import app.deckbox.core.settings.ExpansionCardStyle
import app.deckbox.core.settings.ImageExportConfig
import app.deckbox.core.settings.SortOption
import kotlinx.coroutines.flow.StateFlow

/** How one user's decks, booster packs and cards are laid out and sorted. Each user session has its own. */
interface DisplaySettings {

  var browseCardGridStyle: CardGridStyle
  fun observeBrowseCardGridStyle(): StateFlow<CardGridStyle>

  var expansionCardGridStyle: CardGridStyle
  fun observeExpansionCardGridStyle(): StateFlow<CardGridStyle>

  var expansionCardStyle: ExpansionCardStyle
  fun observeExpansionCardStyle(): StateFlow<ExpansionCardStyle>

  var deckCardConfig: DeckCardConfig
  fun observeDeckCardConfig(): StateFlow<DeckCardConfig>

  var deckSortOrder: SortOption
  fun observeDeckSortOrder(): StateFlow<SortOption>

  var boosterPackSortOrder: SortOption
  fun observeBoosterPackSortOrder(): StateFlow<SortOption>

  var imageExportConfig: ImageExportConfig
  fun observeImageExportConfig(): StateFlow<ImageExportConfig>

  /** Removes the stored values, so that every observer receives the defaults. */
  fun reset()
}
