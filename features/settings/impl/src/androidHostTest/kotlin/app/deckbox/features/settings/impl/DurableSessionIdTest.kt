package app.deckbox.features.settings.impl

import android.content.SharedPreferences
import assertk.assertThat
import assertk.assertions.isEqualTo
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel

/** The id is durable through Android's own providers. */
class DurableSessionIdTest {

  private val scope = CoroutineScope(Dispatchers.Unconfined + Job())
  private val platform = object : PreferencesPlatformComponent {}
  private val disk = mutableMapOf<String, Any?>()

  @AfterTest
  fun tearDown() {
    scope.cancel()
  }

  @Test
  fun aNewIdIsSavedByTheTimeItIsFirstRead() {
    val id = launch().anonymousSessionId

    assertThat(launch().anonymousSessionId).isEqualTo(id)
  }

  private fun launch(): SessionSettingsImpl {
    val preferences = DelayedSharedPreferences(disk)
    return SessionSettingsImpl(
      settings = platform.provideSettings(preferences),
      scope = scope,
      flusher = platform.provideSettingsFlusher(preferences),
    )
  }

  /** Preferences whose `apply` changes memory only, and whose `commit` also saves. Holds strings only. */
  private class DelayedSharedPreferences(
    private val disk: MutableMap<String, Any?>,
  ) : SharedPreferences {
    private val memory = disk.toMutableMap()

    override fun getAll(): Map<String, Any?> = memory

    override fun contains(key: String): Boolean = key in memory

    override fun getString(key: String, defValue: String?): String? = memory[key] as String? ?: defValue

    override fun edit(): SharedPreferences.Editor = Editor()

    override fun getStringSet(key: String, defValues: Set<String>?): Set<String> = unused()

    override fun getInt(key: String, defValue: Int): Int = unused()

    override fun getLong(key: String, defValue: Long): Long = unused()

    override fun getFloat(key: String, defValue: Float): Float = unused()

    override fun getBoolean(key: String, defValue: Boolean): Boolean = unused()

    override fun registerOnSharedPreferenceChangeListener(
      listener: SharedPreferences.OnSharedPreferenceChangeListener,
    ) = unused()

    override fun unregisterOnSharedPreferenceChangeListener(
      listener: SharedPreferences.OnSharedPreferenceChangeListener,
    ) = unused()

    private fun unused(): Nothing = error("Not used by the session id")

    private inner class Editor : SharedPreferences.Editor {
      private val changes = mutableMapOf<String, String?>()

      override fun putString(key: String, value: String?) = apply { changes[key] = value }

      override fun apply() {
        memory.putAll(changes)
      }

      override fun commit(): Boolean {
        apply()
        disk.clear()
        disk.putAll(memory)
        return true
      }

      override fun putStringSet(key: String, values: Set<String>?): SharedPreferences.Editor = unused()

      override fun putInt(key: String, value: Int): SharedPreferences.Editor = unused()

      override fun putLong(key: String, value: Long): SharedPreferences.Editor = unused()

      override fun putFloat(key: String, value: Float): SharedPreferences.Editor = unused()

      override fun putBoolean(key: String, value: Boolean): SharedPreferences.Editor = unused()

      override fun remove(key: String): SharedPreferences.Editor = unused()

      override fun clear(): SharedPreferences.Editor = unused()
    }
  }
}
