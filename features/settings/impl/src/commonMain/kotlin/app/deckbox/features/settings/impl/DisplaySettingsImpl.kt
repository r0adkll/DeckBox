package app.deckbox.features.settings.impl

import app.deckbox.core.di.UserScope
import app.deckbox.core.settings.CardGridStyle
import app.deckbox.core.settings.DeckCardConfig
import app.deckbox.core.settings.DeckCardSlice
import app.deckbox.core.settings.ExpansionCardStyle
import app.deckbox.core.settings.ImageExportConfig
import app.deckbox.core.settings.SortOption
import app.deckbox.core.settings.asString
import app.deckbox.core.settings.fromString
import app.deckbox.features.settings.api.DisplaySettings
import com.russhwolf.settings.ObservableSettings
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.ForScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import dev.zacsweers.metro.binding
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow

@SingleIn(UserScope::class)
@ContributesBinding(UserScope::class, binding = binding<DisplaySettings>())
@Inject
class DisplaySettingsImpl(
  @ForScope(UserScope::class) override val settings: ObservableSettings,
  @ForScope(UserScope::class) override val scope: CoroutineScope,
) : DisplaySettings, AppSettings() {

  private val browseCardGridStyleProperty = enumSetting(KEY_BROWSE_GRID_STYLE, CardGridStyle)
  override var browseCardGridStyle: CardGridStyle by browseCardGridStyleProperty
  override fun observeBrowseCardGridStyle(): StateFlow<CardGridStyle> = browseCardGridStyleProperty.observe()

  private val expansionCardGridStyleProperty = enumSetting(KEY_EXPANSION_GRID_STYLE, CardGridStyle)
  override var expansionCardGridStyle: CardGridStyle by expansionCardGridStyleProperty
  override fun observeExpansionCardGridStyle(): StateFlow<CardGridStyle> = expansionCardGridStyleProperty.observe()

  private val expansionCardStyleProperty = enumSetting(KEY_EXPANSION_CARD_STYLE, ExpansionCardStyle)
  override var expansionCardStyle: ExpansionCardStyle by expansionCardStyleProperty
  override fun observeExpansionCardStyle(): StateFlow<ExpansionCardStyle> = expansionCardStyleProperty.observe()

  private val deckCardConfigProperty = customSetting(
    key = KEY_DECK_CARD_CONFIG,
    defaultValue = DeckCardConfig.DEFAULT,
    getter = { DeckCardConfig(DeckCardSlice.fromString(it)) },
    setter = { it.slices.asString() },
  )
  override var deckCardConfig: DeckCardConfig by deckCardConfigProperty
  override fun observeDeckCardConfig(): StateFlow<DeckCardConfig> = deckCardConfigProperty.observe()

  private val deckSortOrderProperty = enumSetting(KEY_DECK_SORT_ORDER, SortOption)
  override var deckSortOrder: SortOption by deckSortOrderProperty
  override fun observeDeckSortOrder(): StateFlow<SortOption> = deckSortOrderProperty.observe()

  private val boosterPackSortOrderProperty = enumSetting(KEY_BOOSTER_PACK_SORT_ORDER, SortOption)
  override var boosterPackSortOrder: SortOption by boosterPackSortOrderProperty
  override fun observeBoosterPackSortOrder(): StateFlow<SortOption> = boosterPackSortOrderProperty.observe()

  private val imageExportConfigProperty = customSetting(
    key = KEY_IMAGE_EXPORT_CONFIG,
    defaultValue = ImageExportConfig.DEFAULT,
    getter = { ImageExportConfig.fromString(it) },
    setter = { it.asString() },
  )
  override var imageExportConfig: ImageExportConfig by imageExportConfigProperty
  override fun observeImageExportConfig(): StateFlow<ImageExportConfig> = imageExportConfigProperty.observe()

  override fun reset() = DisplayKeys.forEach(settings::remove)
}

internal const val KEY_BROWSE_GRID_STYLE = "pref_browse_grid_style"
internal const val KEY_EXPANSION_GRID_STYLE = "pref_expansion_grid_style"
internal const val KEY_EXPANSION_CARD_STYLE = "pref_expansion_card_style"
internal const val KEY_DECK_CARD_CONFIG = "pref_deck_card_config"
internal const val KEY_DECK_SORT_ORDER = "pref_deck_sort_order"
internal const val KEY_BOOSTER_PACK_SORT_ORDER = "pref_booster_pack_sort_order"
internal const val KEY_IMAGE_EXPORT_CONFIG = "pref_image_export_config"

internal val DisplayKeys = listOf(
  KEY_BROWSE_GRID_STYLE,
  KEY_EXPANSION_GRID_STYLE,
  KEY_EXPANSION_CARD_STYLE,
  KEY_DECK_CARD_CONFIG,
  KEY_DECK_SORT_ORDER,
  KEY_BOOSTER_PACK_SORT_ORDER,
  KEY_IMAGE_EXPORT_CONFIG,
)
