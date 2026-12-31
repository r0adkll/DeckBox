package app.deckbox.features.settings.test

import app.deckbox.core.cards.CardTextMode
import app.deckbox.core.games.Game
import app.deckbox.features.settings.api.GameSettings
import app.deckbox.features.settings.api.GameSettings.Companion.ENGLISH
import app.deckbox.features.settings.api.GameSettings.Companion.JAPANESE
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** In-memory [GameSettings] with the defaults and rules of production, except that every game offers any language. */
class FakeGameSettings : GameSettings {

  private val enabledLanguagesFlows = Game.entries.associateWith { MutableStateFlow(setOf(ENGLISH)) }
  override fun enabledLanguages(game: Game): Set<String> = observeEnabledLanguages(game).value
  override fun observeEnabledLanguages(game: Game): StateFlow<Set<String>> = enabledLanguagesFlows.getValue(game)

  override fun setLanguageEnabled(game: Game, language: String, enabled: Boolean) {
    if (language == ENGLISH) return
    val flow = enabledLanguagesFlows.getValue(game)
    flow.value = if (enabled) flow.value + language else flow.value - language
    if (enabled && language == JAPANESE) japaneseTipDone = true
    if (!enabled && searchLanguage(game) == language) setSearchLanguage(game, ENGLISH)
  }

  private val searchLanguageFlows = Game.entries.associateWith { MutableStateFlow(ENGLISH) }
  override fun searchLanguage(game: Game): String = observeSearchLanguage(game).value
  override fun observeSearchLanguage(game: Game): StateFlow<String> = searchLanguageFlows.getValue(game)

  override fun setSearchLanguage(game: Game, language: String) {
    if (language in enabledLanguages(game)) searchLanguageFlows.getValue(game).value = language
  }

  private val cardTextModeFlow = MutableStateFlow(CardTextMode.English)
  override var cardTextMode: CardTextMode by cardTextModeFlow
  override fun observeCardTextMode(): StateFlow<CardTextMode> = cardTextModeFlow

  private val japaneseTipDoneFlow = MutableStateFlow(false)
  override var japaneseTipDone: Boolean by japaneseTipDoneFlow
  override fun observeJapaneseTipDone(): StateFlow<Boolean> = japaneseTipDoneFlow

  override fun reset() {
    enabledLanguagesFlows.values.forEach { it.value = setOf(ENGLISH) }
    searchLanguageFlows.values.forEach { it.value = ENGLISH }
    cardTextMode = CardTextMode.English
    japaneseTipDone = false
  }
}
