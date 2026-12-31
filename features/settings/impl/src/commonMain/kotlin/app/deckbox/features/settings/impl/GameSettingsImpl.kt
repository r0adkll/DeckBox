package app.deckbox.features.settings.impl

import app.deckbox.core.cards.CardTextMode
import app.deckbox.core.di.UserScope
import app.deckbox.core.games.Game
import app.deckbox.features.settings.api.GameSettings
import app.deckbox.features.settings.api.GameSettings.Companion.ENGLISH
import app.deckbox.features.settings.api.GameSettings.Companion.JAPANESE
import com.russhwolf.settings.ObservableSettings
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.ForScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import dev.zacsweers.metro.binding
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

@SingleIn(UserScope::class)
@ContributesBinding(UserScope::class, binding = binding<GameSettings>())
@Inject
class GameSettingsImpl(
  @ForScope(UserScope::class) override val settings: ObservableSettings,
  @ForScope(UserScope::class) override val scope: CoroutineScope,
  offeredLanguages: OfferedLanguages,
) : GameSettings, AppSettings() {

  private val languages = Game.entries.associateWith { game ->
    GameLanguageSettings(game, settings, scope, offeredLanguages.of(game))
  }

  override fun enabledLanguages(game: Game): Set<String> = languages.getValue(game).enabled
  override fun observeEnabledLanguages(game: Game): StateFlow<Set<String>> = languages.getValue(game).enabledFlow

  override fun setLanguageEnabled(game: Game, language: String, enabled: Boolean) {
    languages.getValue(game).setEnabled(language, enabled)
    if (language == JAPANESE && JAPANESE in enabledLanguages(game)) japaneseTipDone = true
  }

  override fun searchLanguage(game: Game): String = languages.getValue(game).search
  override fun observeSearchLanguage(game: Game): StateFlow<String> = languages.getValue(game).searchFlow

  override fun setSearchLanguage(game: Game, language: String) {
    if (language in enabledLanguages(game)) languages.getValue(game).storedSearch = language
  }

  private val cardTextModeProperty = enumSetting(KEY_CARD_TEXT_MODE, CardTextMode)
  override var cardTextMode: CardTextMode by cardTextModeProperty
  override fun observeCardTextMode(): StateFlow<CardTextMode> = cardTextModeProperty.observe()

  private val japaneseTipDoneProperty = booleanSetting(KEY_JAPANESE_TIP_DONE)
  override var japaneseTipDone: Boolean by japaneseTipDoneProperty
  override fun observeJapaneseTipDone(): StateFlow<Boolean> = japaneseTipDoneProperty.observe()

  override fun reset() = GameKeys.forEach(settings::remove)
}

/**
 * One game's languages. What is stored is limited to what is [offered] when it is read, not when it is written, so a
 * language this build does not offer is kept for one that does.
 */
private class GameLanguageSettings(
  game: Game,
  override val settings: ObservableSettings,
  override val scope: CoroutineScope,
  private val offered: List<String>,
) : AppSettings() {

  private val storedProperty = customSetting(
    key = languagesKey(game),
    defaultValue = emptySet(),
    getter = { it.split(",").filter(String::isNotEmpty).toSet() },
    setter = { it.joinToString(",") },
  )
  private var stored: Set<String> by storedProperty

  private val storedSearchProperty = stringSetting(searchLanguageKey(game), ENGLISH)
  var storedSearch: String by storedSearchProperty

  val enabled: Set<String> get() = enabledOf(stored)
  val enabledFlow: StateFlow<Set<String>> by lazy {
    storedProperty.observe().map(::enabledOf).stateIn(scope, SharingStarted.Eagerly, enabled)
  }

  val search: String get() = searchOf(storedSearch, enabled)
  val searchFlow: StateFlow<String> by lazy {
    combine(storedSearchProperty.observe(), enabledFlow, ::searchOf).stateIn(scope, SharingStarted.Eagerly, search)
  }

  fun setEnabled(language: String, enabled: Boolean) {
    if (language == ENGLISH || language !in offered) return
    stored = if (enabled) stored + language else stored - language
    if (!enabled && storedSearch == language) storedSearch = ENGLISH
  }

  private fun enabledOf(stored: Set<String>): Set<String> = setOf(ENGLISH) + offered.filter { it in stored }

  private fun searchOf(stored: String, enabled: Set<String>): String = if (stored in enabled) stored else ENGLISH
}

internal fun languagesKey(game: Game) = "pref_langs_${game.slug}"
internal fun searchLanguageKey(game: Game) = "pref_search_lang_${game.slug}"
internal const val KEY_CARD_TEXT_MODE = "pref_card_text_mode"
internal const val KEY_JAPANESE_TIP_DONE = "pref_japanese_tip_done"

internal val GameKeys = Game.entries.flatMap { listOf(languagesKey(it), searchLanguageKey(it)) } +
  listOf(KEY_CARD_TEXT_MODE, KEY_JAPANESE_TIP_DONE)
