package app.deckbox.features.settings.impl

import assertk.assertFailure
import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isInstanceOf
import com.russhwolf.settings.MapSettings
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel

class SessionSettingsImplTest {

  private val scope = CoroutineScope(Dispatchers.Unconfined + Job())
  private val storage = DelayedStorage()

  @AfterTest
  fun tearDown() {
    scope.cancel()
  }

  @Test
  fun aNewIdIsSavedByTheTimeItIsFirstRead() {
    val id = storage.launch().anonymousSessionId

    assertThat(storage.launch().anonymousSessionId).isEqualTo(id)
  }

  @Test
  fun aStoredIdIsNotSavedAgain() {
    val session = storage.launch()
    session.anonymousSessionId
    session.anonymousSessionId
    storage.launch().anonymousSessionId

    assertThat(storage.flushes).isEqualTo(1)
  }

  @Test
  fun anIdThatCannotBeSavedIsNotReturned() {
    val session = SessionSettingsImpl(MapSettings(), scope, flusher = { error("disk full") })

    assertFailure { session.anonymousSessionId }.isInstanceOf<IllegalStateException>()
  }

  /** Storage that keeps a write in memory until it is flushed, as each platform's does. */
  private inner class DelayedStorage {
    private val saved = mutableMapOf<String, Any>()
    var flushes = 0

    /** The session settings of a new run of the app, which sees only what was saved. */
    fun launch(): SessionSettingsImpl {
      val memory = saved.toMutableMap()
      val flusher = SettingsFlusher {
        flushes++
        saved.putAll(memory)
      }
      return SessionSettingsImpl(MapSettings(memory), scope, flusher)
    }
  }
}
