package app.deckbox.features.settings.impl

import app.deckbox.core.games.Game
import assertk.assertThat
import assertk.assertions.isLessThanOrEqualTo
import com.russhwolf.settings.MapSettings
import java.util.prefs.Preferences
import kotlin.test.Test

class UserPrefixedKeyLengthTest {

  /** Desktop's preferences throw on a longer key. */
  @Test
  fun prefixedKeysFitDesktopsPreferences() {
    val app = MapSettings()
    val user = UserPrefixedSettings(app, sessionId = "8a4e58d0-2e6e-4766-becc-965718dd9853")
    val longestSlug = Game.entries.maxBy { it.slug.length }.slug

    (DisplayKeys + plannedGameKeys(longestSlug)).forEach { key -> user.putBoolean(key, true) }

    app.keys.forEach { key -> assertThat(key.length, key).isLessThanOrEqualTo(Preferences.MAX_KEY_LENGTH) }
  }

  /** The keys design 0005 gives `GameSettings` (#486). That issue replaces these with its own constants. */
  private fun plannedGameKeys(slug: String) = listOf(
    "pref_langs_$slug",
    "pref_search_lang_$slug",
    "pref_card_text_mode",
    "pref_japanese_tip_done",
  )
}
