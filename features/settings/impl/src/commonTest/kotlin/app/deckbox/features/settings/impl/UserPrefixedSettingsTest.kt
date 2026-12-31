package app.deckbox.features.settings.impl

import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.containsOnly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isNull
import assertk.assertions.isTrue
import com.russhwolf.settings.MapSettings
import kotlin.test.Test

class UserPrefixedSettingsTest {

  private val app = MapSettings(KEY_THEME to "dark", KEY_ANONYMOUS_SESSION_ID to "one")
  private val one = UserPrefixedSettings(app, "one")
  private val two = UserPrefixedSettings(app, "two")

  @Test
  fun valuesAreStoredUnderTheSessionsPrefix() {
    one.putString(KEY_DECK_SORT_ORDER, "legality")

    assertThat(app.getStringOrNull("user:one:pref_deck_sort_order")).isEqualTo("legality")
    assertThat(app.getStringOrNull(KEY_DECK_SORT_ORDER)).isNull()
    assertThat(one.getStringOrNull(KEY_DECK_SORT_ORDER)).isEqualTo("legality")
  }

  @Test
  fun sessionsDoNotSeeEachOthersKeysOrTheApps() {
    app.putString(KEY_DECK_SORT_ORDER, "created-at")
    one.putString(KEY_DECK_SORT_ORDER, "legality")

    assertThat(two.getStringOrNull(KEY_DECK_SORT_ORDER)).isNull()
    assertThat(two.hasKey(KEY_DECK_SORT_ORDER)).isFalse()
    assertThat(one.hasKey(KEY_DECK_SORT_ORDER)).isTrue()
    assertThat(one.hasKey(KEY_THEME)).isFalse()
    assertThat(one.keys).containsOnly(KEY_DECK_SORT_ORDER)
    assertThat(one.size).isEqualTo(1)
  }

  @Test
  fun clearingASessionLeavesTheOtherAndTheAppWideKeys() {
    one.putString(KEY_DECK_SORT_ORDER, "legality")
    one.putBoolean("a_key_from_a_newer_version", true)
    two.putString(KEY_DECK_SORT_ORDER, "created-at")

    DefaultUserSettingsStore(app).clear("one")

    assertThat(one.keys).isEmpty()
    assertThat(app.keys).containsOnly(KEY_THEME, KEY_ANONYMOUS_SESSION_ID, "user:two:pref_deck_sort_order")
  }

  @Test
  fun listenersHearOnlyTheSessionsOwnKey() {
    val heard = mutableListOf<String?>()
    val listener = one.addStringOrNullListener(KEY_DECK_SORT_ORDER) { heard += it }

    app.putString(KEY_DECK_SORT_ORDER, "created-at")
    two.putString(KEY_DECK_SORT_ORDER, "alphabetically")
    one.putString(KEY_DECK_SORT_ORDER, "legality")
    one.clear()
    listener.deactivate()
    one.putString(KEY_DECK_SORT_ORDER, "updated-at")

    assertThat(heard).containsExactly("legality", null)
  }
}
