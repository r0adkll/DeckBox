package app.deckbox.features.settings.impl

import app.cash.turbine.test
import app.deckbox.core.settings.CardGridStyle
import app.deckbox.core.settings.DeckCardConfig
import app.deckbox.core.settings.DeckCardSlice
import app.deckbox.core.settings.ExpansionCardStyle
import app.deckbox.core.settings.ImageExportConfig
import app.deckbox.core.settings.SortOption
import app.deckbox.features.settings.api.DisplaySettings
import app.deckbox.features.settings.api.ThemeMode
import assertk.assertThat
import assertk.assertions.containsOnly
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isNotEqualTo
import assertk.assertions.isTrue
import com.russhwolf.settings.MapSettings
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.runTest

class SettingsImplTest {

  private val scope = CoroutineScope(Dispatchers.Unconfined + Job())
  private val app = MapSettings()
  private val session = SessionSettingsImpl(app, scope, flusher = {})
  private val theme = ThemeSettingsImpl(app, scope)
  private val display = displaySettings()

  private fun displaySettings(sessionId: String = session.anonymousSessionId) =
    DisplaySettingsImpl(UserPrefixedSettings(app, sessionId), scope)

  @AfterTest
  fun tearDown() {
    scope.cancel()
  }

  @Test
  fun theSessionIdIsCreatedOnceAndDiffersBetweenInstalls() {
    val id = session.anonymousSessionId

    assertThat(session.anonymousSessionId).isEqualTo(id)
    assertThat(SessionSettingsImpl(app, scope, flusher = {}).anonymousSessionId).isEqualTo(id)
    assertThat(SessionSettingsImpl(MapSettings(), scope, flusher = {}).anonymousSessionId).isNotEqualTo(id)
  }

  @Test
  fun themeSettingsReadTheKeysAndValuesOfEarlierBuilds() {
    app.putString("pref_theme", "dark")
    app.putBoolean("pref_dynamic_colors", true)

    assertThat(theme.themeMode).isEqualTo(ThemeMode.Dark)
    assertThat(theme.useDynamicColors).isTrue()
  }

  @Test
  fun themeResetEmitsTheDefaultsAndKeepsEverythingElse() = runTest {
    val id = session.anonymousSessionId
    display.deckSortOrder = SortOption.Legality
    theme.useDynamicColors = true
    theme.themeMode = ThemeMode.Light

    theme.observeThemeMode().test {
      assertThat(awaitItem()).isEqualTo(ThemeMode.Light)
      theme.reset()
      assertThat(awaitItem()).isEqualTo(ThemeMode.System)
    }

    assertThat(theme.observeUseDynamicColors().value).isFalse()
    assertThat(app.keys).containsOnly(KEY_ANONYMOUS_SESSION_ID, "user:$id:$KEY_DECK_SORT_ORDER")
  }

  @Test
  fun displaySettingsHaveTheDefaultsOfTheDesign() = assertDisplayDefaults(display)

  @Test
  fun displaySettingsSurviveARestart() {
    display.setEverything()

    val restarted = displaySettings()

    assertThat(restarted.browseCardGridStyle).isEqualTo(CardGridStyle.Large)
    assertThat(restarted.expansionCardGridStyle).isEqualTo(CardGridStyle.Compact)
    assertThat(restarted.expansionCardStyle).isEqualTo(ExpansionCardStyle.Small)
    assertThat(restarted.deckCardConfig).isEqualTo(CARD_CONFIG)
    assertThat(restarted.deckSortOrder).isEqualTo(SortOption.Legality)
    assertThat(restarted.boosterPackSortOrder).isEqualTo(SortOption.CreatedAt)
    assertThat(restarted.imageExportConfig).isEqualTo(EXPORT_CONFIG)
    assertDisplayDefaults(displaySettings("another-session"))
  }

  @Test
  fun displayResetEmitsTheDefaultsAndKeepsEverythingElse() {
    theme.themeMode = ThemeMode.Dark
    display.setEverything()

    display.reset()

    assertDisplayDefaults(display)
    assertThat(app.keys).containsOnly(KEY_ANONYMOUS_SESSION_ID, KEY_THEME)
  }

  @Test
  fun clearingTheSessionEmitsTheDefaults() {
    display.setEverything()

    DefaultUserSettingsStore(app).clear(session.anonymousSessionId)

    assertDisplayDefaults(display)
    assertThat(app.keys).containsOnly(KEY_ANONYMOUS_SESSION_ID)
  }

  @Test
  fun layoutsThatDoNotDecodeReadAsTheDefault() {
    val user = UserPrefixedSettings(app, session.anonymousSessionId)

    listOf("", "not json", "{}", """[{"type":"a.slice.that.is.gone"}]""").forEach { stored ->
      user.putString(KEY_DECK_CARD_CONFIG, stored)
      user.putString(KEY_IMAGE_EXPORT_CONFIG, stored)

      assertDisplayDefaults(displaySettings())
    }
  }

  private fun DisplaySettings.setEverything() {
    browseCardGridStyle = CardGridStyle.Large
    expansionCardGridStyle = CardGridStyle.Compact
    expansionCardStyle = ExpansionCardStyle.Small
    deckCardConfig = CARD_CONFIG
    deckSortOrder = SortOption.Legality
    boosterPackSortOrder = SortOption.CreatedAt
    imageExportConfig = EXPORT_CONFIG
  }

  /** Checks each property and what its observers have received. */
  private fun assertDisplayDefaults(settings: DisplaySettings) = with(settings) {
    assertThat(listOf(browseCardGridStyle, observeBrowseCardGridStyle().value)).containsOnly(CardGridStyle.Small)
    assertThat(listOf(expansionCardGridStyle, observeExpansionCardGridStyle().value)).containsOnly(CardGridStyle.Small)
    assertThat(listOf(expansionCardStyle, observeExpansionCardStyle().value)).containsOnly(ExpansionCardStyle.Large)
    assertThat(listOf(deckCardConfig, observeDeckCardConfig().value)).containsOnly(DeckCardConfig.DEFAULT)
    assertThat(listOf(deckSortOrder, observeDeckSortOrder().value)).containsOnly(SortOption.UpdatedAt)
    assertThat(listOf(boosterPackSortOrder, observeBoosterPackSortOrder().value)).containsOnly(SortOption.UpdatedAt)
    assertThat(listOf(imageExportConfig, observeImageExportConfig().value)).containsOnly(ImageExportConfig.DEFAULT)
  }

  private companion object {
    val CARD_CONFIG = DeckCardConfig(listOf(DeckCardSlice.Tags, DeckCardSlice.Actions.Compact))
    val EXPORT_CONFIG = ImageExportConfig(maxColumns = 4, widthPx = 300, horizontalSpacing = 2, verticalSpacing = 3)
  }
}
