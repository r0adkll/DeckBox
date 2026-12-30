package app.deckbox.common.test.settings

import app.deckbox.common.settings.DeckBoxSettings
import app.deckbox.common.settings.DeckBoxSettings.Theme
import app.deckbox.core.settings.DeckCardConfig
import app.deckbox.core.settings.ExpansionCardStyle
import app.deckbox.core.settings.ImageExportConfig
import app.deckbox.core.settings.PokemonGridStyle
import app.deckbox.core.settings.SortOption
import kotlin.reflect.KProperty
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * In-memory [DeckBoxSettings] with the same defaults as production. Writing a property emits on its
 * observe flow.
 */
class FakeDeckBoxSettings : DeckBoxSettings {

  private val themeFlow = MutableStateFlow(Theme.fromStorageKey(null))
  override var theme: Theme by themeFlow
  override fun observeTheme(): Flow<Theme> = themeFlow

  private val useDynamicColorsFlow = MutableStateFlow(false)
  override var useDynamicColors: Boolean by useDynamicColorsFlow
  override fun observeUseDynamicColors(): Flow<Boolean> = useDynamicColorsFlow

  private val deckSortOrderFlow = MutableStateFlow(SortOption.fromStorageKey(null))
  override var deckSortOrder: SortOption by deckSortOrderFlow
  override fun observeDeckSortOrder(): Flow<SortOption> = deckSortOrderFlow

  private val boosterPackSortOrderFlow = MutableStateFlow(SortOption.fromStorageKey(null))
  override var boosterPackSortOrder: SortOption by boosterPackSortOrderFlow
  override fun observeBoosterPackSortOrder(): Flow<SortOption> = boosterPackSortOrderFlow

  private val expansionCardStyleFlow = MutableStateFlow(ExpansionCardStyle.fromStorageKey(null))
  override var expansionCardStyle: ExpansionCardStyle by expansionCardStyleFlow
  override fun observeExpansionCardStyle(): Flow<ExpansionCardStyle> = expansionCardStyleFlow

  private val deckCardConfigFlow = MutableStateFlow(DeckCardConfig.DEFAULT)
  override var deckCardConfig: DeckCardConfig by deckCardConfigFlow
  override fun observeDeckCardConfig(): Flow<DeckCardConfig> = deckCardConfigFlow

  private val imageExportConfigFlow = MutableStateFlow(ImageExportConfig.DEFAULT)
  override var imageExportConfig: ImageExportConfig by imageExportConfigFlow
  override fun observeImageExportConfig(): Flow<ImageExportConfig> = imageExportConfigFlow

  private val browseCardGridStyleFlow = MutableStateFlow(PokemonGridStyle.fromStorageKey(null))
  override var browseCardGridStyle: PokemonGridStyle by browseCardGridStyleFlow
  override fun observeBrowseCardGridStyle(): Flow<PokemonGridStyle> = browseCardGridStyleFlow

  private val expansionCardGridStyleFlow = MutableStateFlow(PokemonGridStyle.fromStorageKey(null))
  override var expansionCardGridStyle: PokemonGridStyle by expansionCardGridStyleFlow
  override fun observeExpansionCardGridStyle(): Flow<PokemonGridStyle> = expansionCardGridStyleFlow

  private operator fun <T> MutableStateFlow<T>.getValue(thisRef: Any?, property: KProperty<*>): T = value

  private operator fun <T> MutableStateFlow<T>.setValue(thisRef: Any?, property: KProperty<*>, value: T) {
    this.value = value
  }
}
