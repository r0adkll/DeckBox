package app.deckbox.features.settings.impl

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

    (DisplayKeys + GameKeys).forEach { key -> user.putBoolean(key, true) }

    app.keys.forEach { key -> assertThat(key.length, key).isLessThanOrEqualTo(Preferences.MAX_KEY_LENGTH) }
  }
}
