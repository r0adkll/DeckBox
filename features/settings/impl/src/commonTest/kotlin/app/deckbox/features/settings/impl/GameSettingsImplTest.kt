package app.deckbox.features.settings.impl

import app.cash.turbine.test
import app.deckbox.core.cards.CardTextMode
import app.deckbox.core.games.Game
import app.deckbox.features.settings.api.GameSettings
import assertk.assertThat
import assertk.assertions.containsOnly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isSameInstanceAs
import assertk.assertions.isTrue
import com.russhwolf.settings.MapSettings
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.runTest

class GameSettingsImplTest {

  private val scope = CoroutineScope(Dispatchers.Unconfined + Job())
  private val store = MapSettings()
  private val settings = settings()

  private fun settings(pokemonLanguages: List<String> = listOf("en", "ja")): GameSettings = GameSettingsImpl(
    settings = store,
    scope = scope,
    offeredLanguages = { game ->
      when (game) {
        Game.Pokemon -> pokemonLanguages
        Game.Lorcana -> listOf("en", "ja", "fr")
        else -> emptyList()
      }
    },
  )

  @AfterTest
  fun tearDown() {
    scope.cancel()
  }

  @Test
  fun theDefaultsAreThoseOfTheDesign() {
    assertDefaults()
    assertThat(store.keys).isEmpty()
  }

  @Test
  fun englishIsAlwaysOn() {
    settings.setLanguageEnabled(Game.Pokemon, "en", enabled = false)
    assertLanguages(Game.Pokemon, "en")

    settings.setLanguageEnabled(Game.Pokemon, "ja", enabled = true)
    settings.setLanguageEnabled(Game.Pokemon, "en", enabled = false)
    assertLanguages(Game.Pokemon, "en", "ja")

    // Also for a game this build does not have
    assertLanguages(Game.Gundam, "en")
  }

  @Test
  fun observersReceiveEachChange() = runTest {
    assertThat(settings.observeEnabledLanguages(Game.Pokemon))
      .isSameInstanceAs(settings.observeEnabledLanguages(Game.Pokemon))
    assertThat(settings.observeSearchLanguage(Game.Pokemon))
      .isSameInstanceAs(settings.observeSearchLanguage(Game.Pokemon))

    settings.observeEnabledLanguages(Game.Pokemon).test {
      assertThat(awaitItem()).containsOnly("en")
      settings.setLanguageEnabled(Game.Pokemon, "ja", enabled = true)
      assertThat(awaitItem()).containsOnly("en", "ja")
      settings.setLanguageEnabled(Game.Pokemon, "ja", enabled = false)
      assertThat(awaitItem()).containsOnly("en")
    }
  }

  @Test
  fun languagesAreStoredUnderTheKeyOfTheDesign() {
    settings.setLanguageEnabled(Game.Lorcana, "ja", enabled = true)
    settings.setLanguageEnabled(Game.Lorcana, "fr", enabled = true)
    settings.setSearchLanguage(Game.Lorcana, "fr")

    assertThat(store.getStringOrNull("pref_langs_lorcana")).isEqualTo("ja,fr")
    assertThat(store.getStringOrNull("pref_search_lang_lorcana")).isEqualTo("fr")
    assertThat(settings().enabledLanguages(Game.Lorcana)).containsOnly("en", "ja", "fr")
  }

  @Test
  fun storedLanguagesTheGameDoesNotOfferAreDropped() {
    listOf("", ",", "xx", "ja,xx", "JA", "en").forEach { stored ->
      store.putString("pref_langs_pokemon", stored)

      assertLanguages(Game.Pokemon, *listOfNotNull("en", "ja".takeIf { stored == "ja,xx" }).toTypedArray())
    }
  }

  @Test
  fun aLanguageTheGameDoesNotOfferCannotBeSwitchedOn() {
    val englishOnly = settings(pokemonLanguages = listOf("en"))

    englishOnly.setLanguageEnabled(Game.Pokemon, "ja", enabled = true)

    assertThat(englishOnly.enabledLanguages(Game.Pokemon)).containsOnly("en")
    assertThat(englishOnly.japaneseTipDone).isFalse()
    assertThat(store.keys).isEmpty()
  }

  @Test
  fun switchingOffTheSearchLanguageResetsIt() = runTest {
    settings.setLanguageEnabled(Game.Pokemon, "ja", enabled = true)

    settings.observeSearchLanguage(Game.Pokemon).test {
      assertThat(awaitItem()).isEqualTo("en")
      settings.setSearchLanguage(Game.Pokemon, "ja")
      assertThat(awaitItem()).isEqualTo("ja")
      settings.setLanguageEnabled(Game.Pokemon, "ja", enabled = false)
      assertThat(awaitItem()).isEqualTo("en")
      assertThat(settings.searchLanguage(Game.Pokemon)).isEqualTo("en")

      // It stays reset
      settings.setLanguageEnabled(Game.Pokemon, "ja", enabled = true)
      expectNoEvents()
      assertThat(settings.searchLanguage(Game.Pokemon)).isEqualTo("en")
    }
  }

  @Test
  fun switchingOffAnotherLanguageKeepsTheSearchLanguage() {
    settings.setLanguageEnabled(Game.Lorcana, "ja", enabled = true)
    settings.setLanguageEnabled(Game.Lorcana, "fr", enabled = true)
    settings.setSearchLanguage(Game.Lorcana, "ja")

    settings.setLanguageEnabled(Game.Lorcana, "fr", enabled = false)

    assertSearchLanguage(Game.Lorcana, "ja")
  }

  @Test
  fun aSearchLanguageThatIsNoLongerOfferedReadsAsEnglish() {
    settings.setLanguageEnabled(Game.Pokemon, "ja", enabled = true)
    settings.setSearchLanguage(Game.Pokemon, "ja")

    val englishOnly = settings(pokemonLanguages = listOf("en"))

    assertThat(englishOnly.searchLanguage(Game.Pokemon)).isEqualTo("en")
    assertThat(englishOnly.observeSearchLanguage(Game.Pokemon).value).isEqualTo("en")
  }

  @Test
  fun aLanguageThatIsOffCannotBeTheSearchLanguage() {
    settings.setSearchLanguage(Game.Pokemon, "ja")
    settings.setLanguageEnabled(Game.Pokemon, "ja", enabled = true)

    assertSearchLanguage(Game.Pokemon, "en")
  }

  @Test
  fun gamesAreIndependent() {
    settings.setLanguageEnabled(Game.Pokemon, "ja", enabled = true)
    settings.setSearchLanguage(Game.Pokemon, "ja")
    assertLanguages(Game.Lorcana, "en")
    assertSearchLanguage(Game.Lorcana, "en")

    settings.setLanguageEnabled(Game.Lorcana, "ja", enabled = true)
    settings.setSearchLanguage(Game.Lorcana, "ja")
    settings.setLanguageEnabled(Game.Pokemon, "ja", enabled = false)
    assertLanguages(Game.Lorcana, "en", "ja")
    assertSearchLanguage(Game.Lorcana, "ja")
  }

  @Test
  fun cardTextModeRoundTrip() = runTest {
    settings.observeCardTextMode().test {
      assertThat(awaitItem()).isEqualTo(CardTextMode.English)
      settings.cardTextMode = CardTextMode.Printed
      assertThat(awaitItem()).isEqualTo(CardTextMode.Printed)
      assertThat(settings().cardTextMode).isEqualTo(CardTextMode.Printed)
      settings.cardTextMode = CardTextMode.English
      assertThat(awaitItem()).isEqualTo(CardTextMode.English)
      assertThat(settings().cardTextMode).isEqualTo(CardTextMode.English)
    }
  }

  @Test
  fun switchingJapaneseOnIsTheEndOfItsTip() {
    settings.setLanguageEnabled(Game.Lorcana, "fr", enabled = true)
    settings.setLanguageEnabled(Game.Pokemon, "ja", enabled = false)
    assertThat(settings.japaneseTipDone).isFalse()

    settings.setLanguageEnabled(Game.Pokemon, "ja", enabled = true)
    assertThat(settings.japaneseTipDone).isTrue()

    settings.setLanguageEnabled(Game.Pokemon, "ja", enabled = false)
    assertThat(settings.japaneseTipDone).isTrue()
    assertThat(settings.observeJapaneseTipDone().value).isTrue()
  }

  @Test
  fun theTipCanBeDismissed() {
    settings.japaneseTipDone = true

    assertThat(settings().japaneseTipDone).isTrue()
  }

  @Test
  fun switchingJapaneseOffChangesOnlyTheGamesLanguages() {
    store.putString("another_setting", "kept")
    settings.setLanguageEnabled(Game.Pokemon, "ja", enabled = true)
    settings.setSearchLanguage(Game.Pokemon, "ja")
    settings.cardTextMode = CardTextMode.Printed
    val before = store.keys.associateWith { store.getStringOrNull(it) }

    settings.setLanguageEnabled(Game.Pokemon, "ja", enabled = false)

    val changed = store.keys.filter { store.getStringOrNull(it) != before[it] }
    assertThat(changed).containsOnly("pref_langs_pokemon", "pref_search_lang_pokemon")
  }

  @Test
  fun resetEmitsTheDefaultsAndKeepsOtherKeys() {
    store.putString("another_setting", "kept")
    Game.entries.forEach { settings.observeEnabledLanguages(it) }
    settings.observeCardTextMode()
    listOf(Game.Pokemon, Game.Lorcana).forEach { game ->
      settings.setLanguageEnabled(game, "ja", enabled = true)
      settings.setSearchLanguage(game, "ja")
    }
    settings.cardTextMode = CardTextMode.Printed

    settings.reset()

    assertDefaults()
    assertThat(store.keys).containsOnly("another_setting")
  }

  /** Checks each value and what its observers have received. */
  private fun assertDefaults() {
    Game.entries.forEach { game ->
      assertLanguages(game, "en")
      assertSearchLanguage(game, "en")
    }
    assertThat(listOf(settings.cardTextMode, settings.observeCardTextMode().value)).containsOnly(CardTextMode.English)
    assertThat(listOf(settings.japaneseTipDone, settings.observeJapaneseTipDone().value)).containsOnly(false)
  }

  private fun assertLanguages(game: Game, vararg languages: String) {
    assertThat(settings.enabledLanguages(game)).containsOnly(*languages)
    assertThat(settings.observeEnabledLanguages(game).value).containsOnly(*languages)
  }

  private fun assertSearchLanguage(game: Game, language: String) =
    assertThat(listOf(settings.searchLanguage(game), settings.observeSearchLanguage(game).value)).containsOnly(language)
}
