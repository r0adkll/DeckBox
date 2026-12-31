package app.deckbox.features.settings.impl

import assertk.assertThat
import assertk.assertions.isEqualTo
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import platform.Foundation.NSUUID
import platform.Foundation.NSUserDefaults

/** The id is durable through iOS's own providers. */
class DurableSessionIdTest {

  private val scope = CoroutineScope(Dispatchers.Unconfined + Job())
  private val platform = object : PreferencesPlatformComponent {}
  private val suite = "app.deckbox.test.${NSUUID().UUIDString}"

  @AfterTest
  fun tearDown() {
    scope.cancel()
    NSUserDefaults.standardUserDefaults.removePersistentDomainForName(suite)
  }

  @Test
  fun aNewIdIsSavedByTheTimeItIsFirstRead() {
    val defaults = RecordingDefaults(suite)
    val id = SessionSettingsImpl(
      settings = platform.provideSettings(defaults),
      scope = scope,
      flusher = platform.provideSettingsFlusher(defaults),
    ).anonymousSessionId

    // Every instance in one process sees an unsaved write, so what was saved is recorded at each synchronize
    assertThat(defaults.synchronized).isEqualTo(id)
    val fresh = NSUserDefaults(suiteName = suite)
    assertThat(fresh.stringForKey(KEY_ANONYMOUS_SESSION_ID)).isEqualTo(id)
  }

  private class RecordingDefaults(suite: String) : NSUserDefaults(suiteName = suite) {
    var synchronized: String? = null

    override fun synchronize(): Boolean {
      synchronized = stringForKey(KEY_ANONYMOUS_SESSION_ID)
      return super.synchronize()
    }
  }
}
