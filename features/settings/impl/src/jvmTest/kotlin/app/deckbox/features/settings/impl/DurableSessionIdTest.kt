package app.deckbox.features.settings.impl

import assertk.assertThat
import assertk.assertions.isEqualTo
import java.util.prefs.AbstractPreferences
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel

/** The id is durable through desktop's own providers. */
class DurableSessionIdTest {

  private val scope = CoroutineScope(Dispatchers.Unconfined + Job())
  private val platform = object : PreferencesPlatformComponent {}
  private val disk = mutableMapOf<String, String>()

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
    val preferences = DelayedPreferences(disk)
    return SessionSettingsImpl(
      settings = platform.provideSettings(preferences),
      scope = scope,
      flusher = platform.provideSettingsFlusher(preferences),
    )
  }

  /** Preferences that keep a write in memory until they are flushed. */
  private class DelayedPreferences(
    private val disk: MutableMap<String, String>,
  ) : AbstractPreferences(null, "") {
    private val memory = disk.toMutableMap()

    override fun putSpi(key: String, value: String) {
      memory[key] = value
    }

    override fun getSpi(key: String): String? = memory[key]

    override fun removeSpi(key: String) {
      memory.remove(key)
    }

    override fun keysSpi(): Array<String> = memory.keys.toTypedArray()

    override fun flushSpi() {
      disk.clear()
      disk.putAll(memory)
    }

    override fun syncSpi() = Unit

    override fun removeNodeSpi() = Unit

    override fun childrenNamesSpi(): Array<String> = emptyArray()

    override fun childSpi(name: String): AbstractPreferences = error("There are no child nodes")
  }
}
