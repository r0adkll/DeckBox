package app.deckbox.common.settings

import app.deckbox.common.settings.DeckBoxSettings.Theme
import app.deckbox.core.coroutines.DispatcherProvider
import app.deckbox.core.di.UserScope
import app.deckbox.core.settings.DeckCardConfig
import app.deckbox.core.settings.DeckCardSlice
import app.deckbox.core.settings.ExpansionCardStyle
import app.deckbox.core.settings.ImageExportConfig
import app.deckbox.core.settings.PokemonGridStyle
import app.deckbox.core.settings.SortOption
import app.deckbox.core.settings.asString
import app.deckbox.core.settings.fromString
import com.russhwolf.settings.ExperimentalSettingsApi
import com.russhwolf.settings.ObservableSettings
import com.russhwolf.settings.coroutines.toFlowSettings
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import dev.zacsweers.metro.binding
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

@OptIn(ExperimentalSettingsApi::class)
@SingleIn(UserScope::class)
@ContributesBinding(UserScope::class, binding = binding<DeckBoxSettings>())
@Inject
class DeckBoxSettingsImpl(
  override val settings: ObservableSettings,
  private val dispatchers: DispatcherProvider,
) : DeckBoxSettings, AppSettings() {
  private val flowSettings by lazy { settings.toFlowSettings(dispatchers.io) }

  override var theme: Theme by enumSetting(KEY_THEME, Theme)
  override fun observeTheme(): Flow<Theme> {
    return flowSettings.getEnumFlow(KEY_THEME, Theme)
  }

  override var useDynamicColors: Boolean by booleanSetting(KEY_USE_DYNAMIC_COLORS, false)
  override fun observeUseDynamicColors(): Flow<Boolean> {
    return flowSettings.getBooleanFlow(KEY_USE_DYNAMIC_COLORS, false)
  }

  override var deckSortOrder: SortOption by enumSetting(KEY_DECK_SORT_ORDER, SortOption)
  override fun observeDeckSortOrder(): Flow<SortOption> {
    return flowSettings.getEnumFlow(KEY_DECK_SORT_ORDER, SortOption)
  }

  override var boosterPackSortOrder: SortOption by enumSetting(KEY_BOOSTER_PACK_SORT_ORDER, SortOption)
  override fun observeBoosterPackSortOrder(): Flow<SortOption> {
    return flowSettings.getEnumFlow(KEY_BOOSTER_PACK_SORT_ORDER, SortOption)
  }

  override var expansionCardStyle: ExpansionCardStyle by enumSetting(KEY_EXPANSION_CARD_STYLE, ExpansionCardStyle)
  override fun observeExpansionCardStyle(): Flow<ExpansionCardStyle> {
    return flowSettings.getEnumFlow(KEY_EXPANSION_CARD_STYLE, ExpansionCardStyle)
  }

  override var browseCardGridStyle: PokemonGridStyle by enumSetting(KEY_BROWSE_GRID_STYLE, PokemonGridStyle)
  override fun observeBrowseCardGridStyle(): Flow<PokemonGridStyle> {
    return flowSettings.getEnumFlow(KEY_BROWSE_GRID_STYLE, PokemonGridStyle)
  }

  override var expansionCardGridStyle: PokemonGridStyle by enumSetting(KEY_EXPANSION_GRID_STYLE, PokemonGridStyle)
  override fun observeExpansionCardGridStyle(): Flow<PokemonGridStyle> {
    return flowSettings.getEnumFlow(KEY_EXPANSION_GRID_STYLE, PokemonGridStyle)
  }

  override var deckCardConfig: DeckCardConfig by customSetting(
    key = KEY_DECK_CARD_CONFIG,
    defaultValue = DeckCardConfig.DEFAULT,
    getter = { value ->
      DeckCardConfig(DeckCardSlice.fromString(value))
    },
    setter = { config ->
      config.slices.asString()
    },
  )

  override fun observeDeckCardConfig(): Flow<DeckCardConfig> {
    return flowSettings.getStringOrNullFlow(KEY_DECK_CARD_CONFIG)
      .map { value ->
        value?.let { DeckCardConfig(DeckCardSlice.fromString(it)) }
          ?: DeckCardConfig.DEFAULT
      }
  }

  override var imageExportConfig: ImageExportConfig by customSetting(
    key = KEY_IMAGE_EXPORT_CONFIG,
    defaultValue = ImageExportConfig.DEFAULT,
    getter = { ImageExportConfig.fromString(it) },
    setter = { it.asString() },
  )

  override fun observeImageExportConfig(): Flow<ImageExportConfig> {
    return flowSettings.getStringOrNullFlow(KEY_IMAGE_EXPORT_CONFIG)
      .map { value ->
        value?.let { ImageExportConfig.fromString(it) }
          ?: ImageExportConfig.DEFAULT
      }
  }
}

internal const val KEY_THEME = "pref_theme"
internal const val KEY_USE_DYNAMIC_COLORS = "pref_dynamic_colors"
internal const val KEY_DECK_SORT_ORDER = "pref_deck_sort_order"
internal const val KEY_BOOSTER_PACK_SORT_ORDER = "pref_booster_pack_sort_order"
internal const val KEY_EXPANSION_CARD_STYLE = "pref_expansion_card_style"
internal const val KEY_BROWSE_GRID_STYLE = "pref_browse_grid_style"
internal const val KEY_EXPANSION_GRID_STYLE = "pref_expansion_grid_style"
internal const val KEY_DECK_CARD_CONFIG = "pref_deck_card_config"
internal const val KEY_IMAGE_EXPORT_CONFIG = "pref_image_export_config"
